package de.patri.ck.zuendr;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Foto aufnehmen oder aus der Galerie waehlen. Muss in onCreate() der Activity erzeugt werden
 * (die Launcher muessen vor STARTED registriert sein).
 *
 * Hinweis zur Kamera: Deklariert die App die CAMERA-Berechtigung im Manifest (Foto-Aufnahme),
 * wirft ACTION_IMAGE_CAPTURE ohne erteilte Berechtigung eine SecurityException. Deshalb wird sie
 * vor dem Start der Kamera-App abgefragt.
 */
public class PhotoPicker {

    public interface Listener {
        /** Auf dem Main-Thread; fileName liegt bereits in der Ablage. */
        void onPhoto(String fileName);

        void onRemove();
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private final AppCompatActivity activity;
    private final Listener listener;
    private final ActivityResultLauncher<Uri> takePicture;
    private final ActivityResultLauncher<PickVisualMediaRequest> pickMedia;
    private final ActivityResultLauncher<String> cameraPermission;
    private File pendingCapture;

    public PhotoPicker(AppCompatActivity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;

        takePicture = activity.registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
            File f = pendingCapture;
            pendingCapture = null;
            if (f == null) return; // Activity wurde zwischendurch neu erstellt, Aufnahme geht verloren
            if (!ok) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                return;
            }
            process(Uri.fromFile(f), f);
        });

        pickMedia = activity.registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) process(uri, null);
        });

        cameraPermission = activity.registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                launchCamera();
            } else {
                Toast.makeText(activity, R.string.photo_cam_denied, Toast.LENGTH_LONG).show();
            }
        });
    }

    public void show(boolean hasPhoto) {
        List<String> items = new ArrayList<>();
        items.add(activity.getString(R.string.photo_take));
        items.add(activity.getString(R.string.photo_pick));
        if (hasPhoto) items.add(activity.getString(R.string.photo_remove));

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.photo_title)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        takePhoto();
                    } else if (which == 1) {
                        pickFromGallery();
                    } else {
                        listener.onRemove();
                    }
                })
                .show();
    }

    /** Oeffnet die System-Galerie (Foto vom Geraet laden). */
    public void pickFromGallery() {
        pickMedia.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    /** Oeffnet direkt die Kamera (fragt bei Bedarf die Berechtigung ab). */
    public void takePhoto() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File dir = new File(activity.getCacheDir(), "capture");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cache-Ordner nicht anlegbar");
            pendingCapture = File.createTempFile("cap_", ".jpg", dir);
            Uri uri = FileProvider.getUriForFile(
                    activity, activity.getPackageName() + ".fileprovider", pendingCapture);
            takePicture.launch(uri);
        } catch (IOException | ActivityNotFoundException e) {
            pendingCapture = null;
            Toast.makeText(activity, R.string.photo_error, Toast.LENGTH_LONG).show();
        }
    }

    private void process(Uri uri, File temp) {
        EXEC.execute(() -> {
            String name = null;
            try {
                name = PhotoStore.importFromUri(activity.getApplicationContext(), uri);
            } catch (IOException | RuntimeException ignored) {
                // wird unten gemeldet
            }
            if (temp != null) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
            String result = name;
            activity.runOnUiThread(() -> {
                if (result == null) {
                    Toast.makeText(activity, R.string.photo_error, Toast.LENGTH_LONG).show();
                } else if (activity.isDestroyed()) {
                    PhotoStore.delete(activity.getApplicationContext(), result);
                } else {
                    listener.onPhoto(result);
                }
            });
        });
    }
}
