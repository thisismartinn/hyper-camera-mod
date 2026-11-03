package essentialmoments.probe;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Launcher of the probe app: one button per test and one to put all results into one zip in the Downloads folder. */
public final class ProbeMain extends Activity {
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(32, 32, 32, 32);
        TextView head = new TextView(this);
        head.setText("EM Probe - camera tests for the Xiaomi 17 Ultra.\nClose every other camera app first. Run a test, wait for DONE, go back, run the next. At the end press Export and send me the zip from Downloads.");
        col.addView(head);
        add(col, "1  Camera list, keys, poses", new Intent(this, DualProbeActivity.class).putExtra("mode", "info"));
        add(col, "2  Two physical cameras at once (wide + 75mm)", new Intent(this, DualProbeActivity.class).putExtra("mode", "dual"));
        add(col, "3  System bokeh extension at 75mm", new Intent(this, DualProbeActivity.class).putExtra("mode", "ext"));
        add(col, "4  HAL vendor-tag test (75mm)", new Intent(this, HalTestActivity.class));
        add(col, "5  HAL key dump", new Intent(this, HalTestActivity.class).putExtra("keys", true));
        Button ex = new Button(this);
        ex.setText("Export all results to Downloads");
        ex.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                export();
            }
        });
        col.addView(ex);
        status = new TextView(this);
        col.addView(status);
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
    }

    private void add(LinearLayout col, String label, final Intent i) {
        Button bt = new Button(this);
        bt.setText(label);
        bt.setAllCaps(false);
        bt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(i);
            }
        });
        col.addView(bt);
    }

    private void export() {
        try {
            File root = getExternalFilesDir(null);
            String name = "em_probe_" + (System.currentTimeMillis() / 1000) + ".zip";
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, name);
            v.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            OutputStream os = getContentResolver().openOutputStream(u);
            ZipOutputStream z = new ZipOutputStream(os);
            int n = addDir(z, root, "");
            z.close();
            status.setText("Saved Downloads/" + name + " (" + n + " files)");
        } catch (Throwable e) {
            status.setText("Export failed: " + e);
        }
    }

    private static int addDir(ZipOutputStream z, File dir, String prefix) throws Exception {
        int n = 0;
        File[] fs = dir == null ? null : dir.listFiles();
        if (fs == null) {
            return 0;
        }
        for (File f : fs) {
            if (f.isDirectory()) {
                n += addDir(z, f, prefix + f.getName() + "/");
            } else {
                z.putNextEntry(new ZipEntry(prefix + f.getName()));
                InputStream in = new FileInputStream(f);
                byte[] buf = new byte[65536];
                int r;
                while ((r = in.read(buf)) > 0) {
                    z.write(buf, 0, r);
                }
                in.close();
                z.closeEntry();
                n++;
            }
        }
        return n;
    }
}
