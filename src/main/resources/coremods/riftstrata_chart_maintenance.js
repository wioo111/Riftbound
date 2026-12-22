// The existing cartography inputs/result are used unchanged. Transform only the four exact Forge 1.20.1 sites.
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
