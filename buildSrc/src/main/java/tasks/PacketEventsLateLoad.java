package tasks;

import java.io.IOException;
import java.io.BufferedOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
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
        // A writable ZIP filesystem adds platform-specific timestamps to every entry.
        // Stream the archive once and preserve all files, including directory entries.
        Path tmp = Files.createTempFile(jar.getParent(), "shiro-", ".tmp");
        try {
            String injector = PE + "impl/injector/SpigotChannelInjector.class";
            try (var source = new ZipFile(jar.toFile());
                 var out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                if (source.getEntry(injector) == null) throw new IOException("Missing " + injector);
                out.setLevel(Deflater.BEST_COMPRESSION);
                var entries = source.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    ZipEntry copy = new ZipEntry(entry.getName());
                    copy.setTimeLocal(entry.getTimeLocal());
                    out.putNextEntry(copy);
                    try (var in = source.getInputStream(entry)) {
                        if (injector.equals(entry.getName())) {
                            out.write(patchInjector(new ClassReader(in)));
                        } else {
                            in.transferTo(out);
                        }
                    }
                    out.closeEntry();
                }
            }
            Files.move(tmp, jar, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static byte[] patchInjector(ClassReader reader) {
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
        return writer.toByteArray();
    }
}
