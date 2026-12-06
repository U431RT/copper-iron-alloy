import java.nio.file.*;
import java.util.jar.*;
import org.objectweb.asm.*;

/** Compile-only view of the three accesses NeoForge already widens at runtime. */
public final class CompileAccess {
    public static void main(String[] args) throws Exception {
        String minecraftJar = null;
        for (String path : args[0].split(";")) {
            try (JarFile candidate = new JarFile(path)) {
                if (candidate.getJarEntry("net/minecraft/client/gui/screens/MenuScreens.class") != null) {
                    minecraftJar = path;
                    break;
                }
            }
        }
        if (minecraftJar == null) throw new IllegalStateException("Minecraft client classes not found");
        try (JarFile source = new JarFile(minecraftJar);
             JarOutputStream output = new JarOutputStream(Files.newOutputStream(Path.of(args[1])))) {
            for (String name : new String[]{
                    "net/minecraft/client/gui/screens/MenuScreens",
                    "net/minecraft/client/gui/screens/MenuScreens$ScreenConstructor",
                    "net/minecraft/world/inventory/MenuType",
                    "net/minecraft/world/inventory/MenuType$MenuSupplier"}) {
                ClassReader reader = new ClassReader(source.getInputStream(source.getJarEntry(name + ".class")));
                ClassWriter writer = new ClassWriter(0);
                reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                    int expose(int flags) { return (flags & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC; }
                    @Override public void visit(int version, int access, String n, String sig, String parent, String[] interfaces) {
                        super.visit(version, n.contains("$") ? expose(access) : access, n, sig, parent, interfaces);
                    }
                    @Override public void visitInnerClass(String n, String owner, String simple, int access) {
                        boolean target = n.equals("net/minecraft/client/gui/screens/MenuScreens$ScreenConstructor")
                                || n.equals("net/minecraft/world/inventory/MenuType$MenuSupplier");
                        super.visitInnerClass(n, owner, simple, target ? expose(access) : access);
                    }
                    @Override public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] exceptions) {
                        return super.visitMethod(name.endsWith("/MenuType") && method.equals("<init>") ? expose(access) : access,
                                method, desc, sig, exceptions);
                    }
                }, 0);
                output.putNextEntry(new JarEntry(name + ".class"));
                output.write(writer.toByteArray());
                output.closeEntry();
            }
        }
    }
}
