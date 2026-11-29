package com.smwport.mario;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.AssetManager;
import android.os.Bundle;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Pantalla de entrada: revisa que exista smw_assets.dat y abre el juego. */
public class MainActivity extends Activity {
    static final String ASSETS_FILE = "smw_assets.dat";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            showMissing("(no hay almacenamiento disponible para la app)");
            return;
        }
        copyIfMissing(dir, "smw.ini");

        File assets = new File(dir, ASSETS_FILE);
        if (assets.isFile() && assets.length() > 0) {
            startActivity(new Intent(this, SmwActivity.class));
            finish();
        } else {
            showMissing(dir.getAbsolutePath());
        }
    }

    private void showMissing(String dirPath) {
        new AlertDialog.Builder(this)
                .setTitle("Super Mario World")
                .setMessage("Falta el archivo " + ASSETS_FILE + ".\n\n"
                        + "Genéralo en tu PC con tu ROM (ver android/README.md) y cópialo a:\n"
                        + dirPath)
                .setCancelable(false)
                .setPositiveButton("Reintentar", (d, w) -> recreate())
                .setNegativeButton("Salir", (d, w) -> finish())
                .show();
    }

    /** Copia smw.ini desde el APK la primera vez; después el usuario puede editarlo. */
    private void copyIfMissing(File dir, String name) {
        File out = new File(dir, name);
        if (out.exists()) return;
        AssetManager am = getAssets();
        try (InputStream in = am.open(name); OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        } catch (IOException e) {
            // Sin smw.ini el motor usa sus valores por defecto.
        }
    }
}
