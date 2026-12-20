/* Forge 47.3.0 ships this transformer loader. Targets match the 1.20.1 SRG descriptors. */
var ASMAPI = Java.type('net.minecraftforge.coremod.api.ASMAPI');
var O = Java.type('org.objectweb.asm.Opcodes');
var InsnList = Java.type('org.objectweb.asm.tree.InsnList');
var VarInsnNode = Java.type('org.objectweb.asm.tree.VarInsnNode');
var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
var HOOK = 'dev/riftstrata/world/LocalUndergroundBiomes';
function wrapReturn(method, name, desc, loads) {
    var list = method.instructions.toArray(), count = 0;
    for (var i = 0; i < list.length; i++) if (list[i].getOpcode() === O.ARETURN) {
        var patch = new InsnList();
        for (var j = 0; j < loads.length; j++) patch.add(new VarInsnNode(loads[j][0], loads[j][1]));
        patch.add(new MethodInsnNode(O.INVOKESTATIC, HOOK, name, desc, false));
        method.instructions.insertBefore(list[i], patch);
        count++;
    }
    if (count !== 1) throw new Error('Riftstrata incompatible return count for '+method.name+': '+count);
    return method;
}
function initializeCoreMod() {
    var biome = 'net.minecraft.world.level.biome.';
    return {
        'local_biome_value': {
            'target': {'type':'METHOD', 'class':biome+'MultiNoiseBiomeSource',
                'methodName':ASMAPI.mapMethod('m_203407_'),
                'methodDesc':'(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;'},
            'transformer':function(m) {
                return wrapReturn(m,'select','(Lnet/minecraft/core/Holder;Lnet/minecraft/world/level/biome/MultiNoiseBiomeSource;IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;',
                    [[O.ALOAD,0],[O.ILOAD,1],[O.ILOAD,2],[O.ILOAD,3],[O.ALOAD,4]]);
            }
        },
        'local_biome_locate_candidates': {
            'target': {'type':'METHOD','class':biome+'BiomeSource','methodName':ASMAPI.mapMethod('m_207840_'),
                'methodDesc':'()Ljava/util/Set;'},
            'transformer':function(m) {
                return wrapReturn(m,'possible','(Ljava/util/Set;Lnet/minecraft/world/level/biome/BiomeSource;)Ljava/util/Set;',[[O.ALOAD,0]]);
            }
        }
    };
}
