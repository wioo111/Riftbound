// Forge 47.3.0 / MC 1.20.1 exact WorldGenRegion.setBlock SRG m_6933_.
// No gameplay setter transformation; guarded negative result is equivalent to
// the existing native ensureCanWrite refusal. All other calls use the original.
function initializeCoreMod(){
    var A=Java.type('net.minecraftforge.coremod.api.ASMAPI'),O=Java.type('org.objectweb.asm.Opcodes');
    var L=Java.type('org.objectweb.asm.tree.InsnList'),V=Java.type('org.objectweb.asm.tree.VarInsnNode');
    var M=Java.type('org.objectweb.asm.tree.MethodInsnNode'),I=Java.type('org.objectweb.asm.tree.InsnNode');
    var J=Java.type('org.objectweb.asm.tree.JumpInsnNode'),Label=Java.type('org.objectweb.asm.tree.LabelNode');
    var F=Java.type('org.objectweb.asm.tree.FrameNode');
    var owner='net/minecraft/server/level/WorldGenRegion';
    var p='Lnet/minecraft/core/BlockPos;',s='Lnet/minecraft/world/level/block/state/BlockState;';
    return {riftstrataAuthoredWorldgenGuard:{target:{type:'CLASS',name:owner.replace(/\//g,'.')},transformer:function(node){
        var name=A.mapMethod('m_6933_'),desc='('+p+s+'II)Z',method=null;
        for(var n=0;n<node.methods.size();n++){
            var m=node.methods.get(n);if(m.name===name&&m.desc===desc){if(method!==null)throw new Error('ambiguous worldgen setter');method=m;}
        }
        if(method===null)throw new Error('missing exact WorldGenRegion setter');
        var patch=new L(),nativePath=new Label();
        patch.add(new V(O.ALOAD,0));patch.add(new V(O.ALOAD,1));patch.add(new V(O.ALOAD,2));
        patch.add(new M(O.INVOKESTATIC,'dev/riftstrata/world/reshape/AuthoredTerrainGuard','deny','(L'+owner+';'+p+s+')Z',false));
        patch.add(new J(O.IFEQ,nativePath));patch.add(new I(O.ICONST_0));patch.add(new I(O.IRETURN));
        patch.add(nativePath);patch.add(new F(O.F_SAME,0,null,0,null));
        method.instructions.insert(patch);method.maxStack=Math.max(3,method.maxStack);
        return node;
    }}};
}
