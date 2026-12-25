// Forge 47.3.0 / MC 1.20.1 exact WorldGenRegion.setBlock SRG m_6933_.
// No gameplay setter transformation; guarded negative result is equivalent to
// the existing native ensureCanWrite refusal. All other calls use the original.
function initializeCoreMod(){
    var A=Java.type('net.minecraftforge.coremod.api.ASMAPI'),O=Java.type('org.objectweb.asm.Opcodes');
    var L=Java.type('org.objectweb.asm.tree.InsnList'),V=Java.type('org.objectweb.asm.tree.VarInsnNode');
    var M=Java.type('org.objectweb.asm.tree.MethodInsnNode'),I=Java.type('org.objectweb.asm.tree.InsnNode');
    var J=Java.type('org.objectweb.asm.tree.JumpInsnNode'),Label=Java.type('org.objectweb.asm.tree.LabelNode');
    var F=Java.type('org.objectweb.asm.tree.FrameNode'),Field=Java.type('org.objectweb.asm.tree.FieldInsnNode');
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
    }},riftstrataAuthoredOreGuard:{target:{type:'CLASS',name:'net.minecraft.world.level.levelgen.feature.OreFeature'},transformer:function(node){
        var owner='net/minecraft/world/level/levelgen/feature/OreFeature';
        var world='Lnet/minecraft/world/level/WorldGenLevel;';
        var target='net/minecraft/world/level/levelgen/feature/configurations/OreConfiguration$TargetBlockState';
        var desc='('+world+'Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/feature/configurations/OreConfiguration;DDDDDDIIIII)Z';
        var method=null,place=null,setter=null,exit=null;
        for(var i=0;i<node.methods.size();i++){
            var m=node.methods.get(i);if(m.name===A.mapMethod('m_225171_')&&m.desc===desc){if(method!==null)throw new Error('ambiguous native ore target');method=m;}
        }
        if(method===null)throw new Error('missing native ore placement method');
        for(var a=method.instructions.getFirst();a!==null;a=a.getNext()){
            if(a instanceof M&&a.owner===owner&&a.name===A.mapMethod('m_225186_')){if(place!==null)throw new Error('ambiguous native ore predicate');place=a;}
            if(a instanceof M&&a.owner==='net/minecraft/world/level/chunk/LevelChunkSection'&&a.desc==='(III'+s+'Z)'+s){
                if(setter!==null)throw new Error('ambiguous native direct ore setter');setter=a;
            }
        }
        function opcodeNext(a){do{a=a.getNext();}while(a!==null&&a.getOpcode()<0);return a;}
        function opcodePrevious(a){do{a=a.getPrevious();}while(a!==null&&a.getOpcode()<0);return a;}
        if(place===null||setter===null)throw new Error('native ore predicate/setter missing');
        var decision=opcodeNext(place),pop=opcodeNext(setter),increment=opcodeNext(pop),jump=opcodeNext(increment);
        if(!(decision instanceof J)||decision.getOpcode()!==O.IFEQ||pop.getOpcode()!==O.POP
                ||increment.getOpcode()!==O.IINC||!(jump instanceof J)||jump.getOpcode()!==O.GOTO)
            throw new Error('native ore flow changed');
        // Confirm the exact vanilla local holding the actual target block state.
        var state=opcodePrevious(setter),targetField=opcodePrevious(state),targetLocal=opcodePrevious(targetField);
        if(state.getOpcode()!==O.ICONST_0||!(targetField instanceof Field)||targetField.owner!==target
                ||targetField.name!==A.mapField('f_161033_')||!(targetLocal instanceof V)||targetLocal['var']!==58)
            throw new Error('native ore local contract changed');
        // This runs only after the real vanilla canPlaceOre predicate and
        // its original RNG draws, before direct section mutation. On deny
        // jump to the original success-path next-cell label without increment.
        var patch=new L();
        patch.add(new V(O.ALOAD,1));patch.add(new V(O.ALOAD,23));patch.add(new V(O.ALOAD,58));
        patch.add(new Field(O.GETFIELD,target,A.mapField('f_161033_'),s));
        patch.add(new M(O.INVOKESTATIC,'dev/riftstrata/world/reshape/AuthoredTerrainGuard','denyOre','('+world+p+s+')Z',false));
        patch.add(new J(O.IFNE,jump.label));
        method.instructions.insert(decision,patch);method.maxStack=Math.max(3,method.maxStack);
        return node;
    }}};
}
