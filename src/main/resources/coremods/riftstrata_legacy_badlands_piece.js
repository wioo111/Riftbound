// Forge 1.20.1 native constructor only. The static guard changes one copied
// NBT string for exact old paused 59x21x51 Badlands jigsaw identities.
function initializeCoreMod() {
    var O = Java.type('org.objectweb.asm.Opcodes');
    var L = Java.type('org.objectweb.asm.tree.InsnList');
    var V = Java.type('org.objectweb.asm.tree.VarInsnNode');
    var M = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var H = 'dev/riftstrata/world/badlands/LegacyBadlandsPieceMigration';
    var N = 'Lnet/minecraft/nbt/CompoundTag;';
    var D = '(Lnet/minecraft/world/level/levelgen/structure/pieces/StructurePieceSerializationContext;'+N+')V';
    return {
        riftstrataLegacyBadlandsPiece: {
            target: {type:'CLASS',name:'net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece'},
            transformer: function(node) {
                var found=null;
                for(var i=0;i<node.methods.size();i++){
                    var m=node.methods.get(i);
                    if(m.name==='<init>' && m.desc===D){
                        if(found!==null)throw new Error('Riftstrata duplicate native jigsaw serialized constructor');
                        found=m;
                    }
                }
                if(found===null)throw new Error('Riftstrata native jigsaw serialized constructor changed');
                // No use of uninitialized this; static call on the actual argument
                // before super() decodes the original position, bounds and pool element.
                var l=new L();
                l.add(new V(O.ALOAD,2));
                l.add(new M(O.INVOKESTATIC,H,'normalize','('+N+')'+N,false));
                l.add(new V(O.ASTORE,2));
                found.instructions.insert(l);
                if(found.maxStack<1)found.maxStack=1;
                return node;
            }
        }
    };
}
