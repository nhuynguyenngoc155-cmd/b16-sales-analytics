package b16;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

/** Kiểm tra Maven + JUnit chạy được. Sẽ thay bằng test ví dụ catalog và fuzz test (M2). */
class SmokeTest {
    @Test
    void junitWorks() {
        assertEquals(12, 3 + 4 + 5);
    }
}
