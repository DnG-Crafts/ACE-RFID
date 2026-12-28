package dngsoftware.acerfid;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import dngsoftware.acerfid.data.DatabaseBackup;
import dngsoftware.acerfid.data.Filament;
import dngsoftware.acerfid.data.FilamentCatalog;
import dngsoftware.acerfid.data.FilamentCatalog.SpoolSize;
import dngsoftware.acerfid.data.FilamentDao;
import dngsoftware.acerfid.data.FilamentDatabase;
import dngsoftware.acerfid.data.Settings;
import dngsoftware.acerfid.data.Temperatures;
import dngsoftware.acerfid.databinding.ActivityMainBinding;
import dngsoftware.acerfid.nfc.Hex;
import dngsoftware.acerfid.nfc.NfcSession;
import dngsoftware.acerfid.nfc.Ntag;
import dngsoftware.acerfid.nfc.TagData;
import dngsoftware.acerfid.nfc.TagType;
import dngsoftware.acerfid.ui.ColorPickerDialog;
import dngsoftware.acerfid.ui.Colors;
import dngsoftware.acerfid.ui.CustomTagDialog;
import dngsoftware.acerfid.ui.Dialogs;
import dngsoftware.acerfid.ui.FilamentDialog;
import dngsoftware.acerfid.ui.Sounds;
import dngsoftware.acerfid.ui.SpoolmanDialog;
import dngsoftware.acerfid.ui.TagActions;
import dngsoftware.acerfid.ui.TagMemoryAdapter;
import dngsoftware.acerfid.ui.TagMemoryDialog;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements NfcSession.Listener, TagActions {
    private static final String STATE_COLOR = "color";
    private static final String STATE_SIZE = "size";
    private static final String STATE_MATERIAL = "material";
    private static final int DEFAULT_COLOR = 0xFF0000FF;
    private static final String UNREADABLE_PAGE = "-- -- -- --";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService fileExecutor = Executors.newSingleThreadExecutor();
    private ActivityMainBinding main;
    private NfcSession nfc;
    private Sounds sounds;
    private Toast currentToast;
    private ColorPickerDialog colorPicker;

    private ArrayAdapter<Filament> materials;
    /** The selected filament, or null before the list has loaded. */
    private Filament material;
    private int color = DEFAULT_COLOR;
    /** Temperatures just read from a tag, shown in place of the ones stored for the material. */
    private Temperatures tagTemperatures;

    private final OnBackPressedCallback closeDrawer = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            main.drawerLayout.closeDrawer(GravityCompat.START);
        }
    };

    private ActivityResultLauncher<String> exportPicker;
    private ActivityResultLauncher<String[]> importPicker;
    private ActivityResultLauncher<String> cameraPermission;
    private ActivityResultLauncher<Void> camera;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyDarkMode(Settings.DARK_MODE.get(this));
        super.onCreate(savedInstanceState);
        main = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(main.getRoot());
        nfc = new NfcSession(this, this);
        sounds = new Sounds(this);

        registerLaunchers();
        setUpDrawer();
        setUpButtons();
        setUpColorField();

        main.spoolsize.setAdapter(new ArrayAdapter<>(this, R.layout.spinner_item, SpoolSize.values()));
        main.material.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                showMaterial(materials.getItem(position));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        int materialKey = 0;
        if (savedInstanceState != null) {
            color = savedInstanceState.getInt(STATE_COLOR, DEFAULT_COLOR);
            main.spoolsize.setSelection(savedInstanceState.getInt(STATE_SIZE));
            materialKey = savedInstanceState.getInt(STATE_MATERIAL);
        }
        setColor(color);
        loadMaterials(materialKey);
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        // A drawer restored open, as after switching dark mode, is not reported to its listener.
        closeDrawer.setEnabled(main.drawerLayout.isDrawerOpen(GravityCompat.START));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_COLOR, color);
        state.putInt(STATE_SIZE, main.spoolsize.getSelectedItemPosition());
        state.putInt(STATE_MATERIAL, material == null ? 0 : material.dbKey);
    }

    @Override
    protected void onResume() {
        super.onResume();
        nfc.resume();
        if (!nfc.isEnabled()) toast(R.string.please_activate_nfc);
    }

    @Override
    protected void onPause() {
        super.onPause();
        nfc.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        nfc.close();
        sounds.close();
        // Let a backup that is under way finish.
        fileExecutor.shutdown();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (colorPicker != null && colorPicker.isShowing()) colorPicker.rebuild();
    }

    // Setup

    private void registerLaunchers() {
        exportPicker = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/octet-stream"), uri -> {
                    if (uri == null) {
                        toast(R.string.export_cancelled);
                    } else {
                        exportDatabase(uri);
                    }
                });
        importPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) {
                toast(R.string.import_cancelled);
            } else {
                importDatabase(uri);
            }
        });
        cameraPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                launchCamera();
            } else {
                toast(R.string.camera_permission_is_required_to_take_photos);
            }
        });
        camera = registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), photo -> {
            if (photo == null) {
                toast(R.string.photo_capture_cancelled_or_failed);
            } else if (colorPicker != null && colorPicker.isShowing()) {
                colorPicker.setPhoto(photo);
            }
        });
    }

    private void setUpDrawer() {
        setUpSwitch(R.id.nav_launch, Settings.AUTO_LAUNCH, this::allowLaunchFromTag);
        setUpSwitch(R.id.nav_read, Settings.AUTO_READ, enabled -> {});
        setUpSwitch(R.id.nav_dark, Settings.DARK_MODE, MainActivity::applyDarkMode);

        main.navView.setNavigationItemSelectedListener(item -> {
            onDrawerItem(item.getItemId());
            main.drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });

        getOnBackPressedDispatcher().addCallback(this, closeDrawer);
        main.drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(View drawerView) {
                closeDrawer.setEnabled(true);
            }

            @Override
            public void onDrawerClosed(View drawerView) {
                closeDrawer.setEnabled(false);
            }
        });
    }

    private void setUpSwitch(int itemId, Settings setting, Consumer<Boolean> onChange) {
        MenuItem item = main.navView.getMenu().findItem(itemId);
        CompoundButton button = item.getActionView().findViewById(R.id.drawer_switch);
        // Three switches share one id, so automatic state restoration would mix them up.
        button.setSaveEnabled(false);
        button.setChecked(setting.get(this));
        button.setOnCheckedChangeListener((view, checked) -> {
            setting.set(this, checked);
            onChange.accept(checked);
        });
    }

    private void onDrawerItem(int id) {
        if (id == R.id.nav_export) {
            Dialogs.confirm(this, R.string.export_database, getString(R.string.export_database_message),
                    R.string.export, () -> launch(exportPicker, DatabaseBackup.FILE_NAME));
        } else if (id == R.id.nav_import) {
            // Backups are recognised by content, since file apps disagree on their type.
            Dialogs.confirm(this, R.string.import_database, getString(R.string.import_database_message),
                    R.string.import_txt, () -> launch(importPicker, new String[]{"*/*"}));
        } else if (id == R.id.nav_spoolman) {
            SpoolmanDialog.show(this, this, this::openColorPicker);
        } else if (id == R.id.nav_manual) {
            CustomTagDialog.show(this, this, this::openColorPicker);
        } else if (id == R.id.nav_format) {
            confirmFormat();
        } else if (id == R.id.nav_memory) {
            TagMemoryDialog.show(this, this);
        }
    }

    private void setUpButtons() {
        main.readbutton.setOnClickListener(v -> readTag(this::showTagData));
        main.writebutton.setOnClickListener(v -> {
            if (material == null) return;
            SpoolSize size = (SpoolSize) main.spoolsize.getSelectedItem();
            writeTag(material.toTagData(color, size.length));
        });
        main.menubutton.setOnClickListener(v -> main.drawerLayout.openDrawer(GravityCompat.START));
        main.addbutton.setOnClickListener(v -> editFilament(null));
        main.editbutton.setOnClickListener(v -> editFilament(material));
        main.deletebutton.setOnClickListener(v -> {
            Filament doomed = material;
            Dialogs.confirm(this, R.string.delete_filament, doomed.toString(), R.string.delete, () -> {
                filaments().delete(doomed);
                loadMaterials(0);
            });
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setUpColorField() {
        Runnable open = () -> openColorPicker(color, this::setColor);
        main.colorview.setOnClickListener(v -> open.run());
        // This spinner has no list; it only provides the drop-down arrow.
        main.colorspin.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) open.run();
            return true;
        });
    }

    private static void applyDarkMode(boolean enabled) {
        AppCompatDelegate.setDefaultNightMode(
                enabled ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void allowLaunchFromTag(boolean allowed) {
        getPackageManager().setComponentEnabledSetting(new ComponentName(this, LaunchActivity.class),
                allowed ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    // Filaments

    private FilamentDao filaments() {
        return FilamentDatabase.get(this).filaments();
    }

    /** @param selectedKey filament to select, or 0 for the default */
    private void loadMaterials(int selectedKey) {
        List<Filament> all = filaments().getAll();
        int selection = 0;
        for (int i = 0; i < all.size(); i++) {
            Filament filament = all.get(i);
            if (selectedKey != 0 && filament.dbKey == selectedKey) {
                selection = i;
                break;
            }
            if (selection == 0 && filament.toString().equals(FilamentCatalog.DEFAULT_TYPE)) selection = i;
        }
        showMaterials(all, selection);
    }

    private void showMaterials(List<Filament> list, int selection) {
        materials = new ArrayAdapter<>(this, R.layout.spinner_item, list);
        main.material.setAdapter(materials);
        main.material.setSelection(selection);
        // The spinner reports its selection only after layout; do not act on the old one until then.
        material = list.isEmpty() ? null : list.get(selection);
    }

    private void showMaterial(Filament filament) {
        material = filament;
        Temperatures temps = tagTemperatures != null ? tagTemperatures : filament.temperatures();
        tagTemperatures = null;
        showTemperatures(temps);
        int visibility = filament.isEditable() ? View.VISIBLE : View.INVISIBLE;
        main.editbutton.setVisibility(visibility);
        main.deletebutton.setVisibility(visibility);
    }

    private void showTemperatures(Temperatures temps) {
        main.infotext.setText(getString(R.string.info_temps,
                temps.extruderMin, temps.extruderMax, temps.bedMin, temps.bedMax));
    }

    private void editFilament(Filament existing) {
        if (!Settings.CUSTOM_FILAMENT_NOTICE_ACCEPTED.get(this)) {
            Dialogs.confirm(this, R.string.notice, getString(R.string.cf_notice), R.string.accept, () -> {
                Settings.CUSTOM_FILAMENT_NOTICE_ACCEPTED.set(this, true);
                editFilament(existing);
            });
            return;
        }
        FilamentDialog.show(this, this, existing, this::openHelp, filament -> {
            if (existing == null) {
                filament.position = filaments().count();
                filament.dbKey = (int) filaments().insert(filament);
            } else {
                filaments().update(filament);
            }
            loadMaterials(filament.dbKey);
        });
    }

    private void openHelp() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.helpurl))));
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_app_available);
        }
    }

    // Colour

    private void setColor(int newColor) {
        color = newColor;
        main.colorview.setBackgroundColor(newColor);
        main.txtcolor.setText(Colors.toHex(newColor));
        main.txtcolor.setTextColor(Colors.contrasting(newColor));
    }

    private void openColorPicker(int initialColor, Consumer<Integer> onSelected) {
        if (colorPicker != null && colorPicker.isShowing()) return;
        colorPicker = new ColorPickerDialog(this, this, initialColor, this::takePhoto, onSelected);
    }

    private void takePhoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        launch(camera, null);
    }

    private <T> void launch(ActivityResultLauncher<T> launcher, T input) {
        try {
            launcher.launch(input);
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_app_available);
        }
    }

    // Tags

    @Override
    public void onTagFound(byte[] uid) {
        sounds.play();
        toast(getString(R.string.tag_found) + Hex.encode(uid));
        main.tagid.setText(Hex.encode(uid, " "));
        main.tagtype.setText("");
        main.lbltagid.setVisibility(View.VISIBLE);
        main.lbltagtype.setVisibility(View.VISIBLE);
        if (Settings.AUTO_READ.get(this)) readTag(this::showTagData);
    }

    @Override
    public void onTagIdentified(TagType type) {
        main.tagtype.setText(type.label);
    }

    @Override
    public void onUnsupportedTag() {
        main.tagid.setText("");
        main.tagtype.setText("");
        main.lbltagid.setVisibility(View.INVISIBLE);
        main.lbltagtype.setVisibility(View.INVISIBLE);
        toast(R.string.invalid_tag_type);
    }

    private void showTagData(TagData data) {
        setColor(data.color);
        main.spoolsize.setSelection(SpoolSize.fromLength(data.length).ordinal());

        Filament onTag = Filament.fromTag(data);
        List<Filament> list = filaments().getAll();
        int index = indexOf(list, data.material);
        if (index < 0) {
            // Offer it anyway, so the tag's material is shown and can be copied to another tag.
            index = list.size();
            list.add(onTag);
        }
        tagTemperatures = onTag.temperatures();
        showMaterials(list, index);
    }

    /** Finds a material by the name on a tag, which may have been cut short to fit. */
    private static int indexOf(List<Filament> list, String nameOnTag) {
        int shortened = -1;
        for (int i = 0; i < list.size(); i++) {
            String name = list.get(i).toString();
            if (name.equals(nameOnTag)) return i;
            if (shortened < 0 && TagData.materialAsStored(name).equals(nameOnTag)) shortened = i;
        }
        return shortened;
    }

    @Override
    public void readTag(Consumer<TagData> onRead) {
        runOnTag(Ntag::readData, R.string.error_reading_tag, data -> {
            if (data == null) {
                toast(R.string.unknown_or_empty_tag);
            } else {
                onRead.accept(data);
                toast(R.string.data_read_from_tag);
            }
        });
    }

    @Override
    public void writeTag(TagData data) {
        runOnTag(tag -> {
            tag.writeData(data);
            return null;
        }, R.string.error_writing_to_tag, done -> toast(R.string.data_written_to_tag));
    }

    @Override
    public void confirmFormat() {
        Dialogs.confirm(this, R.string.format_tag,
                getString(R.string.this_will_erase_the_data_on_the_tag_and_format_it_for_writing),
                R.string.format, () -> runOnTag(tag -> {
                    tag.format();
                    return null;
                }, R.string.failed_to_format_tag_for_writing, done -> toast(R.string.tag_formatted)));
    }

    @Override
    public void readMemory(Consumer<TagMemory> onRead) {
        runOnTag(MainActivity::readMemory, R.string.error_reading_tag, onRead);
    }

    private static TagMemory readMemory(Ntag tag) throws IOException {
        TagType type = tag.type();
        int readable = 0;
        while (readable < type.pageCount && type.isReadable(readable)) readable++;
        byte[] memory = tag.readPages(0, readable - 1);

        List<TagMemoryAdapter.Row> rows = new ArrayList<>(type.pageCount);
        for (int page = 0; page < type.pageCount; page++) {
            String value = page < readable
                    ? Hex.encode(Arrays.copyOfRange(memory, page * 4, page * 4 + 4), " ")
                    : UNREADABLE_PAGE;
            int icon = page < 2 ? R.drawable.locked
                    : type.isUserPage(page) ? R.drawable.writable : R.drawable.internal;
            rows.add(new TagMemoryAdapter.Row(
                    String.format(Locale.ROOT, "Page %d | %s", page, type.describePage(page)), value, icon));
        }
        return new TagMemory(type.label, rows);
    }

    private <T> void runOnTag(NfcSession.Operation<T> operation, @StringRes int failureMessage,
                              Consumer<T> onSuccess) {
        if (!nfc.hasTag()) {
            toast(R.string.no_nfc_tag_found);
            return;
        }
        nfc.run(operation, new NfcSession.Callback<T>() {
            @Override
            public void onSuccess(T result) {
                onSuccess.accept(result);
            }

            @Override
            public void onFailure(IOException error) {
                toast(failureMessage);
            }
        });
    }

    // Backup

    private void exportDatabase(Uri destination) {
        fileExecutor.execute(() -> {
            try {
                DatabaseBackup.export(getApplicationContext(), destination);
                mainHandler.post(() -> toast(R.string.database_exported_successfully));
            } catch (IOException | RuntimeException e) {
                mainHandler.post(() -> toast(getString(R.string.database_export_failed) + e.getMessage()));
            }
        });
    }

    private void importDatabase(Uri source) {
        fileExecutor.execute(() -> {
            try {
                File staged = DatabaseBackup.fetch(getApplicationContext(), source);
                // The screen queries the database on the main thread, so swap it there too.
                mainHandler.post(() -> restoreDatabase(staged));
            } catch (DatabaseBackup.InvalidBackupException e) {
                mainHandler.post(() -> toast(R.string.incorrect_database_file_selected));
            } catch (IOException | RuntimeException e) {
                mainHandler.post(() -> toast(getString(R.string.database_import_failed) + e.getMessage()));
            }
        });
    }

    private void restoreDatabase(File staged) {
        try {
            DatabaseBackup.restore(getApplicationContext(), staged);
            toast(R.string.database_imported_successfully);
        } catch (IOException e) {
            toast(getString(R.string.database_import_failed) + e.getMessage());
        }
        if (!isDestroyed()) loadMaterials(0);
    }

    // Messages

    @Override
    public void toast(@StringRes int message) {
        toast(getString(message));
    }

    private void toast(String message) {
        if (currentToast != null) currentToast.cancel();
        // Longer messages need longer to read.
        currentToast = Toast.makeText(this, message, message.length() > 40 ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        currentToast.show();
    }
}
