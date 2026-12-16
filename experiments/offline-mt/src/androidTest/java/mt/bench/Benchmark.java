package mt.bench;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Debug;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.android.gms.tasks.Task;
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
        RemoteModelManager manager = RemoteModelManager.getInstance();
        Map<String, Task<Void>> tasks = new LinkedHashMap<>();
        for (String lang : TranslateLanguage.getAllLanguages()) {
            if (lang.equals("en")) continue;
            TranslateRemoteModel pack = new TranslateRemoteModel.Builder(lang).build();
            tasks.put(lang, manager.download(pack, new DownloadConditions.Builder().build()));
        }
        long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(10);
        try (PrintWriter out = new PrintWriter(app.openFileOutput("packs", 0))) {
            for (Map.Entry<String, Task<Void>> entry : tasks.entrySet()) {
                try {
                    Tasks.await(entry.getValue(), Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                    out.println(entry.getKey() + " ok");
                } catch (Exception e) {
                    out.println(entry.getKey() + " " + e);
                }
                out.flush();
            }
        }
    }

    @Test public void matrix() throws Exception {
        offline();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("probes.json")));
             PrintWriter out = new PrintWriter(app.openFileOutput("pairs", 0))) {
            JSONObject probes = new JSONObject(in.readLine());
            List<String> languages = TranslateLanguage.getAllLanguages();
            for (String source : languages) {
                int shard = Integer.parseInt(InstrumentationRegistry.getArguments().getString("part", "0"));
                int count = Integer.parseInt(InstrumentationRegistry.getArguments().getString("parts", "1"));
                if (languages.indexOf(source) % count != shard) continue;
                JSONArray inputs = probes.getJSONArray(source);
                for (String target : languages) {
                    if (source.equals(target)) continue;
                    JSONArray outputs = new JSONArray();
                    JSONArray times = new JSONArray();
                    String error = "";
                    try (Translator t = client(source, target)) {
                        for (int i = 0; i < inputs.length(); i++) {
                            long start = System.nanoTime();
                            String value = Tasks.await(t.translate(inputs.getString(i)), 45, TimeUnit.SECONDS);
                            times.put((System.nanoTime() - start) / 1e6);
                            outputs.put(value);
                        }
                    } catch (Exception e) {
                        error = e.toString();
                    }
                    out.println(new JSONArray().put(source).put(target).put(outputs).put(times).put(error));
                    out.flush();
                }
                offline();
                android.util.Log.i("MTBench", "Finished " + source + " PSS " + Debug.getPss());
            }
            assertFalse(out.checkError());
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
            long peak = 0;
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
