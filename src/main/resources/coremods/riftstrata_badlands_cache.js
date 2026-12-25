// Forge 47.3.0 official_1.20.1: exact AbstractContainerMenu.clicked SRG m_150399_.
// Wrap native method; no changes to slots, click results, payment or packet handling.
function initializeCoreMod() {
    var A=Java.type('net.minecraftforge.coremod.api.ASMAPI');
    var O=Java.type('org.objectweb.asm.Opcodes');
    var Method=Java.type('org.objectweb.asm.tree.MethodNode');
    var V=Java.type('org.objectweb.asm.tree.VarInsnNode');
    var M=Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var I=Java.type('org.objectweb.asm.tree.InsnNode');
    var F=Java.type('org.objectweb.asm.tree.FieldInsnNode');
    var C='net/minecraft/world/inventory/AbstractContainerMenu';
    var H='dev/riftstrata/world/badlands/BadlandsRewardTransfer';
    var P='Lnet/minecraft/world/entity/player/Player;';
    var K='Lnet/minecraft/world/inventory/ClickType;';
    var D='(II'+K+P+')V';
    var B='net/minecraft/world/level/block/entity/RandomizableContainerBlockEntity';
    var R='Lnet/minecraft/resources/ResourceLocation;';
    return {riftstrataBadlandsNativeReward:{target:{type:'CLASS',name:C.replace(/\//g,'.')},transformer:function(node){
        var name=A.mapMethod('m_150399_'),original=null;
        for(var n=0;n<node.methods.size();n++){
            var m=node.methods.get(n);
            if(m.name===name&&m.desc===D){if(original!==null)throw new Error('ambiguous chest click target');original=m;}
        }
        if(original===null)throw new Error('missing native chest click target');
        original.name='riftstrata$nativeClicked';
        var wrap=new Method(O.ASM9,original.access,name,D,original.signature,null),ins=wrap.instructions;
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ILOAD,1));ins.add(new V(O.ALOAD,3));ins.add(new V(O.ALOAD,4));
        ins.add(new M(O.INVOKESTATIC,H,'before','(L'+C+';I'+K+P+')Ljava/lang/Object;',false));ins.add(new V(O.ASTORE,5));
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ILOAD,1));ins.add(new V(O.ILOAD,2));ins.add(new V(O.ALOAD,3));ins.add(new V(O.ALOAD,4));
        ins.add(new M(O.INVOKESPECIAL,C,original.name,D,false));
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ALOAD,4));ins.add(new V(O.ALOAD,5));
        ins.add(new M(O.INVOKESTATIC,H,'after','(L'+C+';'+P+'Ljava/lang/Object;)V',false));ins.add(new I(O.RETURN));
        wrap.maxStack=5;wrap.maxLocals=6;node.methods.add(wrap);return node;
    }},riftstrataBadlandsActualLoot:{target:{type:'CLASS',name:B.replace(/\//g,'.')},transformer:function(node){
        var name=A.mapMethod('m_59640_'),field=A.mapField('f_59605_'),desc='('+P+')V',original=null;
        for(var n=0;n<node.methods.size();n++){
            var m=node.methods.get(n);
            if(m.name===name&&m.desc===desc){if(original!==null)throw new Error('ambiguous native unpack target');original=m;}
        }
        if(original===null)throw new Error('missing native unpack target');
        original.name='riftstrata$nativeUnpackLoot';
        var wrap=new Method(O.ASM9,original.access,name,desc,original.signature,null),ins=wrap.instructions;
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ALOAD,0));ins.add(new F(O.GETFIELD,B,field,R));
        ins.add(new M(O.INVOKESTATIC,H,'beforeLoot','(L'+B+';'+R+')Ljava/lang/Object;',false));ins.add(new V(O.ASTORE,2));
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ALOAD,1));ins.add(new M(O.INVOKESPECIAL,B,original.name,desc,false));
        ins.add(new V(O.ALOAD,0));ins.add(new V(O.ALOAD,0));ins.add(new F(O.GETFIELD,B,field,R));ins.add(new V(O.ALOAD,2));
        ins.add(new M(O.INVOKESTATIC,H,'afterLoot','(L'+B+';'+R+'Ljava/lang/Object;)V',false));ins.add(new I(O.RETURN));
        wrap.maxStack=3;wrap.maxLocals=3;node.methods.add(wrap);return node;
    }}};
}
