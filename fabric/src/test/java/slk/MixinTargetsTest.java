package slk;

import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * 差し込み先がなくなってもコンパイルは通り、起動して初めて落ちる。
 * ゲームを起動せずに、すべての対象クラスを読み込んで Mixin を適用する。
 */
class MixinTargetsTest {
    @Test
    void everyMixinApplies() {
        assertDoesNotThrow(() -> MixinEnvironment.getCurrentEnvironment().audit());
    }
}
