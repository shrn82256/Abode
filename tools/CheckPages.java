// Check arm64 ELF load segments for 16 KiB alignment in an APK or merged library directory.
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

public final class CheckPages {
    private static int checked;
    private static int failed;

    private static void inspect(String name, byte[] bytes) throws IOException {
        if (!name.contains("arm64-v8a/") || !name.endsWith(".so")) return;
        ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt(0) != 0x464c457f || b.get(4) != 2 || b.getShort(18) != 183) {
            throw new IOException("Expected arm64 ELF in " + name);
        }
        int start = Math.toIntExact(b.getLong(32));
        int size = Short.toUnsignedInt(b.getShort(54));
        int count = Short.toUnsignedInt(b.getShort(56));
        boolean ok = true;
        int loads = 0;
        for (int i = 0; i < count; i++) {
            int entry = start + i * size;
            if (b.getInt(entry) != 1) continue;
            loads++;
            ok &= b.getLong(entry + 48) >= 16384;
            ok &= (b.getLong(entry + 8) - b.getLong(entry + 16)) % 16384 == 0;
        }
        if (loads == 0) throw new IOException("Missing load segments in " + name);
        checked++;
        if (!ok) failed++;
        System.out.println((ok ? "Aligned " : "Misaligned ") + Path.of(name).getFileName());
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Pass an APK or merged library directory");
        Path input = Path.of(args[0]);
        if (Files.isDirectory(input)) {
            try (var files = Files.walk(input)) {
                for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                    inspect(file.toString(), Files.readAllBytes(file));
                }
            }
        } else {
            try (ZipFile apk = new ZipFile(input.toFile())) {
                for (var item : apk.stream().filter(e -> e.getName().endsWith(".so")).toList()) {
                    try (var stream = apk.getInputStream(item)) {
                        inspect(item.getName(), stream.readAllBytes());
                    }
                }
            }
        }
        System.out.printf("Checked %d libraries, %d failures%n", checked, failed);
        if (checked == 0 || failed > 0) System.exit(1);
    }
}
