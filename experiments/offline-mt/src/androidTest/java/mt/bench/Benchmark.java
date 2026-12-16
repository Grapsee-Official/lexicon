package mt.bench;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Debug;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class Benchmark {
    final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();

    Translator client(String source, String target) {
        return Translation.getClient(new TranslatorOptions.Builder()
            .setSourceLanguage(source).setTargetLanguage(target).build());
    }

    @Test public void download() throws Exception {
        try (Translator t = client("es", "pt")) {
            Tasks.await(t.downloadModelIfNeeded(), 6, TimeUnit.MINUTES);
        }
    }

    void offline() {
        assertNull(app.getSystemService(ConnectivityManager.class).getActiveNetwork());
    }

    @Test public void measure() throws Exception {
        offline();
        Map<String, Translator> clients = new HashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("input.jsonl")));
             PrintWriter out = new PrintWriter(app.openFileOutput("results", 0))) {
            String line;
            int peak = 0;
            int n = 0;
            while ((line = in.readLine()) != null) {
                JSONArray row = new JSONArray(line);
                String source = row.getString(0);
                long start = System.nanoTime();
                if (!clients.containsKey(source)) clients.put(source, client(source, row.getString(1)));
                String result = Tasks.await(clients.get(source).translate(row.getString(2)), 60, TimeUnit.SECONDS);
                double ms = (System.nanoTime() - start) / 1e6;
                if (n++ % 50 == 0) {
                    offline();
                    peak = Math.max(peak, Debug.getPss());
                }
                out.println(new JSONArray().put(result).put(ms).put(peak));
            }
            assertEquals(4024, n);
            assertFalse(out.checkError());
            offline();
        } finally {
            for (Translator t : clients.values()) t.close();
        }
    }
}
