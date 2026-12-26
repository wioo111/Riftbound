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
    }},riftstrataLostVillageBeeCandidate:{target:{type:'CLASS',name:'net.minecraft.world.level.levelgen.feature.treedecorators.BeehiveDecorator'},transformer:function(node){
        // Forge 47.3.0 / MC 1.20.1. Native predicate's positive branch only:
        // retain the vanilla shuffled same-height log-adjacent candidate list,
        // p/SOUTH air checks, first allowed winner, nest setter and bee storage.
        // A mismatch returns the ORIGINAL class (no partially edited method).
        var MethodNode=Java.type('org.objectweb.asm.tree.MethodNode');
        var Dynamic=Java.type('org.objectweb.asm.tree.InvokeDynamicInsnNode'),Handle=Java.type('org.objectweb.asm.Handle');
        var bee='net/minecraft/world/level/levelgen/feature/treedecorators/BeehiveDecorator';
        var ctx='net/minecraft/world/level/levelgen/feature/treedecorators/TreeDecorator$Context';
        var bp='net/minecraft/core/BlockPos',direction='net/minecraft/core/Direction';
        var desc='(L'+ctx+';L'+bp+';)Z',airDesc='(L'+bp+';)Z',dirDesc='L'+direction+';';
        var predicateName=A.mapMethod('m_226020_'),airName=A.mapMethod('m_226059_'),relativeName=A.mapMethod('m_121945_');
        var facingName=A.mapField('f_202294_'),placeName=A.mapMethod('m_214187_'),setterName=A.mapMethod('m_226061_');
        function need(ok,msg){if(!ok)throw new Error(msg);}
        function nextOp(n){do{n=n.getNext();}while(n!==null&&n.getOpcode()<0);return n;}
        function previousOp(n){do{n=n.getPrevious();}while(n!==null&&n.getOpcode()<0);return n;}
        function executable(m){var a=[];for(var n=m.instructions.getFirst();n!==null;n=n.getNext())if(n.getOpcode()>=0)a.push(n);return a;}
        function methodCall(n,opcode,cl,nm,ds,itf){return n instanceof M&&n.getOpcode()===opcode&&n.owner===cl&&n.name===nm&&n.desc===ds&&n.itf===itf;}
        function field(n,opcode,cl,nm,ds){return n instanceof Field&&n.getOpcode()===opcode&&n.owner===cl&&n.name===nm&&n.desc===ds;}
        function same(a,b){return a!==null&&b!==null&&a.equals(b);}
        function validatePredicate(m){
            need(m.access===(O.ACC_PRIVATE|O.ACC_STATIC|O.ACC_SYNTHETIC)&&m.maxStack===3&&m.maxLocals===2&&m.tryCatchBlocks.size()===0,'native bee predicate access/locals/handlers changed');
            var a=executable(m);need(a.length===14,'native bee predicate instruction roster changed');
            var op=[O.ALOAD,O.ALOAD,O.INVOKEVIRTUAL,O.IFEQ,O.ALOAD,O.ALOAD,O.GETSTATIC,O.INVOKEVIRTUAL,O.INVOKEVIRTUAL,O.IFEQ,O.ICONST_1,O.GOTO,O.ICONST_0,O.IRETURN];
            for(var k=0;k<op.length;k++)need(a[k].getOpcode()===op[k],'native bee predicate opcode '+k);
            need(a[0] instanceof V&&a[0]['var']===0&&a[1] instanceof V&&a[1]['var']===1&&a[4] instanceof V&&a[4]['var']===0&&a[5] instanceof V&&a[5]['var']===1,'native bee predicate argument slots');
            need(methodCall(a[2],O.INVOKEVIRTUAL,ctx,airName,airDesc,false)&&methodCall(a[8],O.INVOKEVIRTUAL,ctx,airName,airDesc,false),'native two air checks');
            need(field(a[6],O.GETSTATIC,bee,facingName,dirDesc)&&methodCall(a[7],O.INVOKEVIRTUAL,bp,relativeName,'('+dirDesc+')L'+bp+';',false),'native south-relative air check');
            need(a[3] instanceof J&&a[9] instanceof J&&a[11] instanceof J&&same(a[3].label,a[9].label)&&same(nextOp(a[3].label),a[12])&&same(nextOp(a[11].label),a[13]),'native bee predicate branch endpoints');
            return a[10];
        }
        try{
            var method=null,methodIndex=-1,place=null,init=null;
            for(var i=0;i<node.methods.size();i++){
                var m=node.methods.get(i);
                if(m.name===predicateName&&m.desc===desc){need(method===null,'ambiguous exact native bee predicate');method=m;methodIndex=i;}
                if(m.name===placeName&&m.desc==='(L'+ctx+';)V'){need(place===null,'ambiguous native bee decorator place');place=m;}
                if(m.name==='<clinit>'&&m.desc==='()V'){need(init===null,'ambiguous native bee decorator clinit');init=m;}
            }
            need(method!==null&&place!==null&&init!==null,'native bee methods absent');validatePredicate(method);
            // Prove the actual static facing is SOUTH, not a changed direction.
            var writes=0;for(var a=init.instructions.getFirst();a!==null;a=a.getNext())if(field(a,O.PUTSTATIC,bee,facingName,dirDesc)){
                writes++;need(field(previousOp(a),O.GETSTATIC,direction,'SOUTH',dirDesc),'native bee facing is not SOUTH');
            }
            need(writes===1,'native bee facing initialization changed');
            // The exact private predicate must be bound at the original native
            // Stream.filter / findFirst call, before the sole native nest setter
            // and native beehive lookup. Do not substitute another candidate list.
            var links=0,filterIndex=-1,placeSetIndex=-1,beIndex=-1,shuffleIndex=-1;
            var body=executable(place);
            // Exact ASM-normalized executable shape of both pinned mapped/SRG
            // original place methods; alternate modded control flow stays vanilla.
            need(body.map(function(n){return n.getOpcode();}).join(',')==='25,182,58,25,185,25,180,149,155,177,25,182,58,25,182,58,25,185,154,25,3,185,192,182,4,100,25,3,185,192,182,4,96,184,167,25,3,185,192,182,4,96,25,6,185,96,25,25,185,4,100,185,192,182,184,54,25,185,21,186,185,186,185,184,185,192,58,25,185,153,177,25,184,25,185,25,186,185,185,58,25,182,153,177,25,25,182,192,178,182,178,178,182,192,182,25,182,25,182,192,178,185,25,186,182,177','native bee place instruction roster changed');
            for(var k=0;k<body.length;k++){
                var a=body[k];if(a instanceof Dynamic){
                    for(var h=0;h<a.bsmArgs.length;h++){
                        var arg=a.bsmArgs[h];if(arg instanceof Handle&&arg.getOwner()===bee&&arg.getName()===predicateName&&arg.getDesc()===desc){
                            links++;need(arg.getTag()===O.H_INVOKESTATIC&&!arg.isInterface(),'native predicate method handle');
                            need(k+2<body.length&&methodCall(body[k+1],O.INVOKEINTERFACE,'java/util/stream/Stream','filter','(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;',true)&&methodCall(body[k+2],O.INVOKEINTERFACE,'java/util/stream/Stream','findFirst','()Ljava/util/Optional;',true),'native bee candidate first-choice flow');filterIndex=k;
                        }
                    }
                }
                if(methodCall(a,O.INVOKESTATIC,'java/util/Collections','shuffle','(Ljava/util/List;)V',false)){need(shuffleIndex<0,'ambiguous native bee shuffle');shuffleIndex=k;}
                if(methodCall(a,O.INVOKEVIRTUAL,ctx,setterName,'(L'+bp+';'+s+')V',false)){need(placeSetIndex<0,'ambiguous native bee nest setter');placeSetIndex=k;}
                if(methodCall(a,O.INVOKEINTERFACE,'net/minecraft/world/level/LevelSimulatedReader',A.mapMethod('m_141902_'),'(L'+bp+';Lnet/minecraft/world/level/block/entity/BlockEntityType;)Ljava/util/Optional;',true)){need(beIndex<0,'ambiguous native bee block entity lookup');beIndex=k;}
            }
            need(links===1&&shuffleIndex>=0&&filterIndex>shuffleIndex&&placeSetIndex>filterIndex&&beIndex>placeSetIndex,'native bee selection/place/BE flow changed');
            // Build on a private MethodNode copy. Until the final single list
            // replacement, an exception leaves the actual incoming method intact.
            var cloned=new MethodNode(method.access,method.name,method.desc,method.signature,Java.to(method.exceptions.toArray(),'java.lang.String[]'));
            method.accept(cloned);var positive=validatePredicate(cloned);
            var patch=new L();patch.add(new V(O.ALOAD,0));patch.add(new V(O.ALOAD,1));
            patch.add(new M(O.INVOKESTATIC,'dev/riftstrata/world/lostvillage/LostVillageBeeDecorationGuard','allowNativeBeeCandidate',desc,false));
            cloned.instructions.insertBefore(positive,patch);cloned.instructions.remove(positive);
            cloned.maxStack=Math.max(3,cloned.maxStack);
            A.log('INFO','RIFTSTRATA_LOST_VILLAGE_BEE_HOOK_READY exact native candidate filter verified',Java.to([],'java.lang.Object[]'));
            node.methods.set(methodIndex,cloned); // final operation: atomically publish only the verified clone
        }catch(problem){
            // No node edit is attempted until the exact ABI and complete flow
            // have passed. Unknown modded/native signatures retain vanilla.
            Java.type('java.lang.System').out.println('RIFTSTRATA_LOST_VILLAGE_BEE_HOOK_HOLD native candidate ABI/flow unavailable: '+problem);
        }
        return node;
    }}};
}
