package dev.kerti.sketches.patient.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

public class PidTest {

    @ParameterizedTest
    @CsvSource({"1,P00000018", "2,P00000026", "1234,P00012344", "9999999,P99999997", "10000000,P100000009"})
    void addsCheckDigit(long number, String pid) {
        assertThat(Pid.of(number)).isEqualTo(pid);
    }

    // for the first 10k PIDs, no two PIDs differ in only one digit
    @Test
    void oneWrongDigitNeverGivesAnotherPid() {
        Set<String> seen = new HashSet<>();

        for (int number = 0; number < 10_000; number++) {
            String pid = Pid.of(number);

            // compare every PID with one planked position rotated through the entire PID string
            // start at 1 to skip the "P"
            for (int position = 1; position < pid.length(); position++) {
                String blanked = pid.substring(0, position) + "_" + pid.substring(position + 1);
                boolean isNew = seen.add(blanked);
                assertThat(isNew).isTrue();
            }
        }
    }
}
