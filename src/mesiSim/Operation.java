package mesiSim;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Operation {
    final int address;
    final boolean nRW;
    final boolean nop;
    private static Pattern pattern = Pattern.compile("^\\s*([01])\\s+([0-9A-Fa-f]{1,8})");

    public Operation(String line) {
        if (line == null) {
            nop = true;
            nRW = false;
            address = 0;
            return;
        }
        Matcher m = pattern.matcher(line);
        if (m.matches()) {
            nop = false;
            nRW = "1".equals(m.group(1));
            address = Integer.parseInt(m.group(2), 16);
        } else {
            nop = true;
            nRW = false;
            address = 0;
        }
    }

    @Override
    public String toString() {
        if (nop)
            return "NOP";
        return String.format("%d %x", nRW ? 1 : 0, address);
    }
}
