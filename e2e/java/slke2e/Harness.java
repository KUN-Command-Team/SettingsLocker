package slke2e;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** 別スレッドから、メインスレッドでの操作と判定を順に実行する。 */
final class Harness {
    final Minecraft mc = Minecraft.getInstance();
    private final Path out;
    private final List<String> lines = new ArrayList<>();
    private int failed;

    Harness(Path out) {
        this.out = out;
    }

    <T> T get(Supplier<T> supplier) {
        return mc.submit(supplier).join();
    }

    void run(Runnable runnable) {
        mc.submit(runnable).join();
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean await(BooleanSupplier condition, int seconds) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            if (get(condition::getAsBoolean)) return true;
            sleep(100);
        }
        return false;
    }

    /** 条件が数秒以内に成り立てば PASS */
    void check(String name, BooleanSupplier condition, Supplier<String> detail) {
        boolean ok;
        String info = "";
        try {
            ok = await(condition, 8);
            if (!ok) info = get(detail);
        } catch (Throwable e) {
            ok = false;
            info = String.valueOf(e);
        }
        record(name, ok, info);
    }

    void check(String name, BooleanSupplier condition) {
        check(name, condition, () -> "");
    }

    void record(String name, boolean ok, String info) {
        if (!ok) failed++;
        add((ok ? "PASS " : "FAIL ") + name + (info.isEmpty() ? "" : " : " + info));
    }

    void section(String name, Runnable body) {
        try {
            body.run();
        } catch (Throwable e) {
            e.printStackTrace();
            record(name + " (exception)", false, String.valueOf(e));
        }
    }

    private void add(String line) {
        System.out.println("[E2E] " + line);
        lines.add(line);
        write(out.resolveSibling(out.getFileName() + ".progress"));
    }

    private void write(Path path) {
        try {
            Files.write(path, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    void finish() {
        lines.add("DONE failed=" + failed + " total=" + lines.size());
        Path temp = out.resolveSibling(out.getFileName() + ".tmp");
        write(temp);
        try {
            Files.move(temp, out, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
