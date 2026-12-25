// Preserve vanilla cartography and trade transfers. Exact Forge 1.20.1 guards precede moving a result.
function initializeCoreMod() {
    var API = Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var O = Java.type('org.objectweb.asm.Opcodes');
    var L = Java.type('org.objectweb.asm.tree.InsnList');
    var I = Java.type('org.objectweb.asm.tree.InsnNode');
    var V = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var J = Java.type('org.objectweb.asm.tree.JumpInsnNode');
    var Label = Java.type('org.objectweb.asm.tree.LabelNode');
    var Frame = Java.type('org.objectweb.asm.tree.FrameNode');
    var Field = Java.type('org.objectweb.asm.tree.FieldInsnNode');
    var M = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var Method = Java.type('org.objectweb.asm.tree.MethodNode');
    var TypeInsn = Java.type('org.objectweb.asm.tree.TypeInsnNode');
    var S = 'Lnet/minecraft/world/item/ItemStack;';
    var P = 'Lnet/minecraft/world/entity/player/Player;';
    var W = 'Lnet/minecraft/world/level/Level;';
    var C = 'Lnet/minecraft/world/inventory/CartographyTableMenu;';
    var B = 'Lnet/minecraft/core/BlockPos;';
    var H = 'dev/riftstrata/world/crafts/ChartMaintenance';
    function call(name, desc) { return new M(O.INVOKESTATIC,H,name,desc,false); }
    function method(cl, sr, desc, transform) {
        return {target:{type:'METHOD',class:cl,methodName:API.mapMethod(sr),methodDesc:desc},transformer:transform};
    }
    function guard(list, failure) {
        var next = new Label();
        list.add(new J(O.IFNE,next));
        failure(list);
        list.add(next);
        list.add(new Frame(O.F_SAME,0,null,0,null));
    }
    return {
        // Atomic installation marker: if this transform is unavailable, Java
        // never submits an absence visitor to vanilla's create-on-read scan.
        riftstrataVirginSurvey: {target:{type:'CLASS',name:'net.minecraft.world.level.chunk.storage.RegionFileStorage'},transformer:function(node){
            var owner='net/minecraft/world/level/chunk/storage/RegionFileStorage';
            var helper='dev/riftstrata/world/wayfinding/WayfindingRegionRead',probe=helper+'$Absence';
            var cp='Lnet/minecraft/world/level/ChunkPos;',dir='Ljava/nio/file/Path;';
            var cache='Lit/unimi/dsi/fastutil/longs/Long2ObjectLinkedOpenHashMap;';
            var name=API.mapMethod('m_196956_'),desc='('+cp+'Lnet/minecraft/nbt/StreamTagVisitor;)V';
            for(var i=0;i<node.methods.size();i++){
                var m=node.methods.get(i);if(m.name!==name||m.desc!==desc)continue;
                var l=new L(), vanilla=new Label();
                l.add(new V(O.ALOAD,2));l.add(new TypeInsn(O.INSTANCEOF,probe));l.add(new J(O.IFEQ,vanilla));
                l.add(new V(O.ALOAD,2));l.add(new TypeInsn(O.CHECKCAST,probe));l.add(new V(O.ALOAD,1));
                l.add(new V(O.ALOAD,0));l.add(new Field(O.GETFIELD,owner,API.mapField('f_63700_'),dir));
                l.add(new V(O.ALOAD,0));l.add(new Field(O.GETFIELD,owner,API.mapField('f_63699_'),cache));
                l.add(new M(O.INVOKESTATIC,helper,'examine','(L'+probe+';'+cp+dir+cache+')V',false));
                l.add(new I(O.RETURN));l.add(vanilla);l.add(new Frame(O.F_SAME,0,null,0,null));
                m.instructions.insert(l);m.maxStack=Math.max(m.maxStack,4);
                node.interfaces.add(helper+'$Installed');return node;
            }
            throw new Error('missing exact region scan target');
        }},
        // MerchantResultSlot inherits Slot.mayPickup in Forge 47.3.0. Preserve the
        // parent predicate and add the tagged-chart check before ordinary pickup.
        riftstrataSurveyTradePickup: {target:{type:'CLASS',name:'net.minecraft.world.inventory.MerchantResultSlot'},transformer:function(node){
            var name=API.mapMethod('m_8010_'), desc='('+P+')Z';
            for(var i=0;i<node.methods.size();i++){
                var old=node.methods.get(i);
                if(old.name===name&&old.desc===desc)throw new Error('merchant pickup target changed');
            }
            var m=new Method(O.ASM9,O.ACC_PUBLIC,name,desc,null,null), ins=m.instructions;
            ins.add(new V(O.ALOAD,0));ins.add(new V(O.ALOAD,1));
            ins.add(new M(O.INVOKESPECIAL,'net/minecraft/world/inventory/Slot',name,desc,false));
            guard(ins,function(a){a.add(new I(O.ICONST_0));a.add(new I(O.IRETURN));});
            ins.add(new V(O.ALOAD,0));
            ins.add(new M(O.INVOKEVIRTUAL,'net/minecraft/world/inventory/Slot',API.mapMethod('m_7993_'),'()'+S,false));
            ins.add(new V(O.ALOAD,1));
            ins.add(new M(O.INVOKESTATIC,'dev/riftstrata/world/wayfinding/WayfindingMerchantCheckout','mayPickup','('+S+P+')Z',false));
            ins.add(new I(O.IRETURN));m.maxStack=2;m.maxLocals=2;
            node.methods.add(m);return node;
        }},
        // Shift-click enters MerchantMenu.quickMoveStack before onTake. Reject
        // stale maps before moveItemStackTo can merge them into the inventory.
        riftstrataSurveyTradeQuick: method('net.minecraft.world.inventory.MerchantMenu','m_7648_','('+P+'I)'+S,function(node){
            var l=new L();
            l.add(new V(O.ALOAD,0));l.add(new V(O.ALOAD,1));l.add(new V(O.ILOAD,2));
            l.add(new M(O.INVOKESTATIC,'dev/riftstrata/world/wayfinding/WayfindingMerchantCheckout','allowQuickMove',
                '(Lnet/minecraft/world/inventory/MerchantMenu;'+P+'I)Z',false));
            guard(l,function(out){
                out.add(new Field(O.GETSTATIC,'net/minecraft/world/item/ItemStack',API.mapField('f_41583_'),S));
                out.add(new I(O.ARETURN));
            });
            node.instructions.insert(l);return node;
        }),
        riftstrataCompassInput: method('net.minecraft.world.inventory.CartographyTableMenu$4','m_5857_','('+S+')Z',function(node) {
            var l = new L();
            l.add(new V(O.ALOAD,1)); l.add(call('compass','('+S+')Z'));
            var next = new Label();
            l.add(new J(O.IFEQ,next)); l.add(new I(O.ICONST_1)); l.add(new I(O.IRETURN)); l.add(next);
            l.add(new Frame(O.F_SAME,0,null,0,null));
            node.instructions.insert(l); return node;
        }),
        riftstrataCompassPreview: method('net.minecraft.world.inventory.CartographyTableMenu','m_278586_','('+S+S+S+W+B+')V',function(node) {
            var l = new L();
            l.add(new V(O.ALOAD,0)); l.add(new V(O.ALOAD,1)); l.add(new V(O.ALOAD,2));
            l.add(new V(O.ALOAD,4)); l.add(new V(O.ALOAD,5)); l.add(call('preview','('+C+S+S+W+B+')Z'));
            var next = new Label();
            l.add(new J(O.IFEQ,next)); l.add(new I(O.RETURN)); l.add(next);
            l.add(new Frame(O.F_SAME,0,null,0,null));
            node.instructions.insert(l); return node;
        }),
        riftstrataCompassPickup: {target:{type:'CLASS',name:'net.minecraft.world.inventory.CartographyTableMenu$5'},transformer:function(node) {
            var name = API.mapMethod('m_8010_');
            for (var i=0;i<node.methods.size();i++) {
                var existing=node.methods.get(i);
                if (existing.name===name && existing.desc==='('+P+')Z') throw new Error('cartography pickup target changed');
            }
            var m = new Method(O.ASM9,O.ACC_PUBLIC,name,'('+P+')Z',null,null);
            m.instructions.add(new V(O.ALOAD,0));
            m.instructions.add(new M(O.INVOKEVIRTUAL,'net/minecraft/world/inventory/Slot',API.mapMethod('m_7993_'),'()'+S,false));
            m.instructions.add(new V(O.ALOAD,1)); m.instructions.add(call('mayPickup','('+S+P+')Z'));
            m.instructions.add(new I(O.IRETURN)); m.maxStack=2; m.maxLocals=2;
            node.methods.add(m); return node;
        }},
        riftstrataCompassQuickMove: method('net.minecraft.world.inventory.CartographyTableMenu','m_7648_','('+P+'I)'+S,function(node) {
            var l = new L();
            l.add(new V(O.ALOAD,0)); l.add(new V(O.ALOAD,1)); l.add(new V(O.ILOAD,2));
            l.add(call('allowQuickMove','('+C+P+'I)Z'));
            guard(l,function(out) {
                out.add(new Field(O.GETSTATIC,'net/minecraft/world/item/ItemStack',API.mapField('f_41583_'),S));
                out.add(new I(O.ARETURN));
            });
            node.instructions.insert(l); return node;
        }),
        riftstrataCompassCraft: method('net.minecraft.world.item.MapItem','m_7836_','('+S+W+P+')V',function(node) {
            var l = new L();
            l.add(new V(O.ALOAD,1)); l.add(new V(O.ALOAD,2));
            l.add(call('crafted','('+S+W+')V')); node.instructions.insert(l);return node;
        })
    };
}
