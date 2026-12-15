package tasks;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** PacketEvents 2.13.0 passes a nullable getUser result to updatePlayer during late init. */
public final class PacketEventsLateLoad {
    private static final String PE = "ac/shiro/libs/packetevents/";
    private static final String SIGNATURE = "(L" + PE + "api/protocol/player/User;Ljava/lang/Object;)V";

    private PacketEventsLateLoad() {}

    public static void patch(Path jar) throws IOException {
        try (var zip = FileSystems.newFileSystem(jar, java.util.Map.of())) {
            Path injector = zip.getPath(PE + "impl/injector/SpigotChannelInjector.class");
            ClassReader reader = new ClassReader(Files.readAllBytes(injector));
            ClassWriter writer = new ClassWriter(reader, 0);
            reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                private boolean found;

                @Override
                public MethodVisitor visitMethod(int access, String name, String desc,
                                                 String signature, String[] exceptions) {
                    MethodVisitor method = super.visitMethod(access, name, desc, signature, exceptions);
                    if (!name.equals("updatePlayer") || !desc.equals(SIGNATURE)
                            || (access & Opcodes.ACC_STATIC) != 0) return method;
                    found = true;
                    return new MethodVisitor(Opcodes.ASM9, method) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            // Skip only this connection. The rest of init must run to completion.
                            Label ready = new Label();
                            visitVarInsn(Opcodes.ALOAD, 1);
                            visitJumpInsn(Opcodes.IFNONNULL, ready);
                            visitInsn(Opcodes.RETURN);
                            visitLabel(ready);
                            visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                        }
                    };
                }

                @Override
                public void visitEnd() {
                    if (!found) throw new IllegalStateException("Review PacketEvents late-load fix after upgrade");
                    super.visitEnd();
                }
            }, 0);
            Files.write(injector, writer.toByteArray());
        }
    }
}
