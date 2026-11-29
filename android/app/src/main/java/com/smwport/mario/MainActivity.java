package com.smwport.mario;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Pantalla de entrada. Si falta smw_assets.dat abre directamente el selector de archivos
 * del teléfono, así no hace falta acceder a Android/data.
 */
public class MainActivity extends Activity {
    static final String ASSETS_FILE = "smw_assets.dat";
    private static final String STATE_PICKED = "picked";
    private static final int REQ_PICK = 1;

    // Cabecera que verifica el engine (kAssets_Sig, 48 bytes) y cantidad de assets (offset 80).
    private static final int[] SIG = {
            83, 109, 119, 95, 118, 48, 32, 32, 32, 32, 32, 32, 32, 32, 10, 0,
            143, 172, 2, 101, 163, 153, 156, 201, 42, 65, 190, 221, 118, 82, 125, 87,
            101, 180, 169, 50, 23, 46, 231, 197, 102, 171, 123, 98, 164, 216, 133, 86
    };
    private static final int HEADER_LEN = 88;
    private static final int ASSET_COUNT = 179;   // kNumberOfAssets en assets/smw_assets.h

    private File dir;
    private boolean picked = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        picked = state != null && state.getBoolean(STATE_PICKED, false);

        dir = getExternalFilesDir(null);
        if (dir == null) {
            Toast.makeText(this, "No hay almacenamiento disponible para la app", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        copyIfMissing(dir, "smw.ini");

        if (isValid(new File(dir, ASSETS_FILE))) {
            openGame();
        } else if (!picked) {
            pickFile();              // primera vez: directo al selector
        } else {
            showMissing();           // volvió de cancelar o de rotar la pantalla
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(STATE_PICKED, picked);
    }

    private void pickFile() {
        picked = true;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");   // el .dat no tiene tipo MIME propio
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Este teléfono no tiene selector de archivos", Toast.LENGTH_LONG).show();
            showMissing();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK) return;
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            showMissing();
            return;
        }
        importFile(data.getData());
    }

    /** Copia el archivo elegido a la carpeta de la app, validándolo antes de dejarlo en su sitio. */
    private void importFile(Uri uri) {
        final File dst = new File(dir, ASSETS_FILE);
        final File tmp = new File(dir, ASSETS_FILE + ".tmp");
        new Thread(() -> {
            String error = null;
            try {
                copyUri(uri, tmp);
                if (!isValid(tmp)) {
                    error = "Ese archivo no es un smw_assets.dat válido";
                    tmp.delete();
                } else {
                    dst.delete();
                    if (!tmp.renameTo(dst)) error = "No se pudo guardar smw_assets.dat";
                }
            } catch (IOException e) {
                error = "No se pudo leer el archivo elegido";
                tmp.delete();
            }
            final String err = error;
            runOnUiThread(() -> {
                if (err == null) {
                    openGame();
                } else {
                    Toast.makeText(MainActivity.this, err, Toast.LENGTH_LONG).show();
                    showMissing();
                }
            });
        }).start();
    }

    private void copyUri(Uri uri, File to) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(to)) {
            if (in == null) throw new IOException("sin acceso al archivo");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    /** Revisa la cabecera: firma de 48 bytes y cantidad de assets. */
    private static boolean isValid(File f) {
        if (!f.isFile() || f.length() < HEADER_LEN) return false;
        byte[] h = new byte[HEADER_LEN];
        try (InputStream in = new java.io.FileInputStream(f)) {
            int got = 0;
            while (got < HEADER_LEN) {
                int n = in.read(h, got, HEADER_LEN - got);
                if (n < 0) return false;
                got += n;
            }
        } catch (IOException e) {
            return false;
        }
        for (int i = 0; i < SIG.length; i++) {
            if ((h[i] & 0xff) != SIG[i]) return false;
        }
        int count = (h[80] & 0xff) | (h[81] & 0xff) << 8 | (h[82] & 0xff) << 16 | (h[83] & 0xff) << 24;
        return count == ASSET_COUNT;
    }

    private void openGame() {
        startActivity(new Intent(this, SmwActivity.class));
        finish();
    }

    private void showMissing() {
        new AlertDialog.Builder(this)
                .setTitle("Super Mario World")
                .setMessage("Falta el archivo " + ASSETS_FILE + ".\n\n"
                        + "Elige el archivo que generaste en tu PC (ver android/README.md).")
                .setCancelable(false)
                .setPositiveButton("Elegir archivo", (d, w) -> pickFile())
                .setNegativeButton("Salir", (d, w) -> finish())
                .show();
    }

    /** Copia smw.ini desde el APK la primera vez; después el usuario puede editarlo. */
    private void copyIfMissing(File d, String name) {
        File out = new File(d, name);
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
