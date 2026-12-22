import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;
import org.openjdk.nashorn.api.scripting.ScriptObjectMirror;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

/** Tests the actual shipped JS on a real Forge 1.20.1 SRG server jar without launching a game. */
class CraftsChartBytecodeCheck {
    public static void main(String... args) throws Exception {
        var engine = new NashornScriptEngineFactory().getScriptEngine();
        engine.eval(Files.readString(Path.of(args[0])));
        var script = (ScriptObjectMirror) engine.eval("initializeCoreMod()");
        var actual = new HashMap<String, ClassNode>();
        try (var zip = new ZipFile(args[1])) {
            for (var transform : script.values()) {
                var entry = (ScriptObjectMirror) transform;
                var spec = (ScriptObjectMirror) entry.get("target");
                boolean clazz = "CLASS".equals(spec.get("type"));
                String name = ((String) spec.get(clazz ? "name" : "class")).replace('.', '/');
                ClassNode node=actual.get(name);
                if (node==null) {
                    node=new ClassNode();
                    try (var in=zip.getInputStream(zip.getEntry(name+".class"))) { new ClassReader(in).accept(node,0); }
                    actual.put(name,node);
                }
                Object input=node;
                if (!clazz) {
                    input=node.methods.stream().filter(m -> m.name.equals(spec.get("methodName")) && m.desc.equals(spec.get("methodDesc"))).findFirst().orElseThrow(() -> new AssertionError(spec.toString()));
                }
                var fn = (ScriptObjectMirror) entry.get("transformer");
                if (fn.call(entry,input)!=input) throw new AssertionError("transform replaces target");
            }
        }
        var hooks = new HashMap<String,Integer>();
        for (var node : actual.values()) {
            var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            var reread=new ClassNode();
            new ClassReader(writer.toByteArray()).accept(reread,0);
            for (MethodNode method : reread.methods) {
                boolean target=false;
                for (var insn:method.instructions) if (insn instanceof MethodInsnNode m
                        && m.owner.equals("dev/riftstrata/world/crafts/ChartMaintenance")) {
                    if (m.getOpcode()!=Opcodes.INVOKESTATIC) throw new AssertionError("nonstatic hook");
                    hooks.merge(m.name,1,Integer::sum);
                    target=true;
                }
                if (target) new Analyzer<>(new BasicVerifier()).analyze(reread.name,method);
            }
        }
        if (!hooks.equals(Map.of("compass",1,"preview",1,"mayPickup",1,"allowQuickMove",1,"crafted",1)))
            throw new AssertionError(hooks);
        System.out.println("PASS actual Forge SRG methods: "+hooks);
    }
}
