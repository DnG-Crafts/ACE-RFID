package dngsoftware.acerfid.ui;

import android.app.Dialog;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Consumer;
import dngsoftware.acerfid.R;
import dngsoftware.acerfid.data.Filament;
import dngsoftware.acerfid.data.FilamentCatalog;
import dngsoftware.acerfid.data.FilamentName;
import dngsoftware.acerfid.data.Temperatures;
import dngsoftware.acerfid.databinding.AddDialogBinding;
import java.util.Arrays;

/** Adds a custom filament or edits an existing one. */
public final class FilamentDialog {
    private final AppCompatActivity activity;
    private final AddDialogBinding views;
    private final Dialog dialog;

    /**
     * @param existing filament to edit, or null to add one
     * @param onSave   receives the edited filament, or a new one that has no position yet
     */
    public static void show(AppCompatActivity activity, TagActions actions, Filament existing, Runnable openHelp,
                     Consumer<Filament> onSave) {
        new FilamentDialog(activity, existing, openHelp, actions, onSave);
    }

    private FilamentDialog(AppCompatActivity activity, Filament existing, Runnable openHelp,
                           TagActions actions, Consumer<Filament> onSave) {
        this.activity = activity;
        views = AddDialogBinding.inflate(activity.getLayoutInflater());
        dialog = Dialogs.fullScreen(activity, views.getRoot());

        views.lbltitle.setText(existing == null ? R.string.add_filament : R.string.edit_filament);
        views.btnsave.setText(existing == null ? R.string.add : R.string.save);
        views.vendor.setAdapter(adapter(FilamentCatalog.VENDORS));
        views.type.setAdapter(adapter(FilamentCatalog.TYPES));
        views.chkvendor.setOnClickListener(v -> showVendorInput());
        views.btncls.setOnClickListener(v -> dialog.dismiss());
        views.btnhlp.setOnClickListener(v -> openHelp.run());

        if (existing == null) {
            setType(FilamentCatalog.DEFAULT_TYPE);
            setTemperatures(FilamentCatalog.defaultTemperatures(FilamentCatalog.DEFAULT_TYPE));
        } else {
            fill(existing);
        }
        showVendorInput();
        fillTemperaturesWhenTypeChanges();

        views.btnsave.setOnClickListener(v -> {
            if (hasBlankField()) {
                actions.toast(R.string.fill_all_fields);
                return;
            }
            Filament filament = existing == null ? new Filament() : existing;
            save(filament);
            onSave.accept(filament);
            dialog.dismiss();
        });
        Dialogs.show(activity, dialog);
    }

    private ArrayAdapter<String> adapter(String[] items) {
        return new ArrayAdapter<>(activity, R.layout.spinner_item, items);
    }

    private void fill(Filament filament) {
        FilamentName name = FilamentName.parse(filament.toString(), FilamentCatalog.TYPES);
        if (name != null) {
            setType(name.type);
            views.txtserial.setText(name.serial);
            int vendor = Arrays.asList(FilamentCatalog.VENDORS).indexOf(name.vendor);
            if (vendor >= 0) {
                views.vendor.setSelection(vendor);
            } else {
                views.chkvendor.setChecked(true);
                views.txtvendor.setText(name.vendor);
            }
        }
        setTemperatures(filament.temperatures());
    }

    private void setType(String type) {
        views.type.setSelection(Arrays.asList(FilamentCatalog.TYPES).indexOf(type));
    }

    private void setTemperatures(Temperatures temps) {
        views.txtextmin.setText(String.valueOf(temps.extruderMin));
        views.txtextmax.setText(String.valueOf(temps.extruderMax));
        views.txtbedmin.setText(String.valueOf(temps.bedMin));
        views.txtbedmax.setText(String.valueOf(temps.bedMax));
    }

    /** Switches between the vendor list and free text. */
    private void showVendorInput() {
        boolean custom = views.chkvendor.isChecked();
        int list = custom ? View.INVISIBLE : View.VISIBLE;
        views.vendor.setVisibility(list);
        views.vendorborder.setVisibility(list);
        views.lblvendor.setVisibility(list);
        views.layoutVendor.setVisibility(custom ? View.VISIBLE : View.INVISIBLE);
    }

    private void fillTemperaturesWhenTypeChanges() {
        views.type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            // The spinner also reports the initial selection, which must not replace saved values.
            private int current = views.type.getSelectedItemPosition();

            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == current) return;
                current = position;
                setTemperatures(FilamentCatalog.defaultTemperatures(FilamentCatalog.TYPES[position]));
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private boolean hasBlankField() {
        return text(views.txtserial).isEmpty() || text(views.txtextmin).isEmpty() || text(views.txtextmax).isEmpty()
                || text(views.txtbedmin).isEmpty() || text(views.txtbedmax).isEmpty()
                || (views.chkvendor.isChecked() && text(views.txtvendor).isEmpty());
    }

    private void save(Filament filament) {
        String vendor = views.chkvendor.isChecked()
                ? text(views.txtvendor) : (String) views.vendor.getSelectedItem();
        String type = (String) views.type.getSelectedItem();
        Temperatures temps = new Temperatures(number(views.txtextmin), number(views.txtextmax),
                number(views.txtbedmin), number(views.txtbedmax));
        Filament edited = new Filament(
                new FilamentName(vendor, type, text(views.txtserial)).toString(), "", "", temps);
        filament.filamentName = edited.filamentName;
        filament.filamentID = edited.filamentID;
        filament.filamentVendor = edited.filamentVendor;
        filament.filamentParam = edited.filamentParam;
    }

    private static String text(EditText field) {
        return field.getText().toString().trim();
    }

    private static int number(EditText field) {
        return Integer.parseInt(text(field));
    }
}
