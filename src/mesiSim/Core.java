package mesiSim;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Scanner;

public class Core {
    private ArrayList<Operation> operations;
    private int clk;

    public Core(File f) throws IOException {
        try (Scanner s = new Scanner(f)) {
            operations = new ArrayList<>();
            clk = 0;
            while (s.hasNextLine())
                operations.add(new Operation(s.nextLine()));
        }
    }

    public boolean hlt() {
        return clk >= operations.size();
    }

    public Operation tick() {
        if (hlt())
            return new Operation(null);
        return operations.get(clk++);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (hlt())
            sb.append("HLT\n");
        for (int i = 0, size = operations.size(); i < size; i++) {
            sb.append(i == clk ? "=>" : "  ");
            sb.append(operations.get(i));
            if (i < size - 1)
                sb.append('\n');
        }
        return sb.toString();
    }

}
