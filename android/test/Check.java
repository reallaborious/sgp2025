package app.spgp;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

public final class Check {
    public static void main(String[] args) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        int count = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            String[] v = line.split("\t", -1);
            for (int i = 0; i < v.length; i++) {
                v[i] = new String(Base64.getDecoder().decode(v[i]), StandardCharsets.UTF_8);
            }
            boolean trim = Boolean.parseBoolean(v[4]);
            String output = Spgp.generate(v[0], v[1], Integer.parseInt(v[2]), v[3],
                    trim, Boolean.parseBoolean(v[5]));
            if (!output.equals(v[6]) || !Spgp.domain(v[1], trim).equals(v[7])
                    || !Spgp.prefill(v[1]).equals(v[8])) {
                throw new AssertionError("Mismatch at case " + count);
            }
            count++;
        }
        if (count != 840 || Spgp.DEFAULT_LENGTH != 10) throw new AssertionError();
        List<String> history = new ArrayList<>();
        for (String item : Arrays.asList("Example.test", "x.example.test", "Example.test",
                "a.EXAMPLE.test", "https://user:demo@site.test/token")) {
            Spgp.remember(history, item);
        }
        if (!Spgp.matches(history, "EXAM").equals(Arrays.asList(
                "Example.test", "a.EXAMPLE.test", "x.example.test"))) throw new AssertionError();
        history.remove("Example.test");
        if (Spgp.matches(history, "").size() != 2) throw new AssertionError();
        System.out.println(count + " cases matched both scripts. Domain history checks passed.");
    }
}
