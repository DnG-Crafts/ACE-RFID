package dngsoftware.acerfid.ui;

import android.app.Dialog;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import dngsoftware.acerfid.R;
import dngsoftware.acerfid.databinding.ManualDialogBinding;
import dngsoftware.acerfid.nfc.TagData;
import java.util.Locale;

/** Edits every field of a tag by hand. */
public final class CustomTagDialog {

    public interface ColorChooser {
        void choose(int initialColor, Consumer<Integer> onSelected);
    }

    private interface Rule {
        /** Returns the problem with the text, or 0 if there is none. */
        @StringRes int check(String text);
    }

    private final AppCompatActivity activity;
    private final TagActions actions;
    private final ManualDialogBinding views;

    public static void show(AppCompatActivity activity, TagActions actions, ColorChooser colorChooser) {
        new CustomTagDialog(activity, actions, colorChooser, defaults());
    }

    public static void show(AppCompatActivity activity, TagActions actions, ColorChooser colorChooser,
                            TagData initial) {
        new CustomTagDialog(activity, actions, colorChooser, initial == null ? defaults() : initial);
    }

    private CustomTagDialog(AppCompatActivity activity, TagActions actions, ColorChooser colorChooser,
                            TagData initial) {
        this.activity = activity;
        this.actions = actions;
        views = ManualDialogBinding.inflate(activity.getLayoutInflater());
        Dialog dialog = Dialogs.fullScreen(activity, views.getRoot());

        fill(initial);
        validate(views.txttype, 1, 0);
        validate(views.txtcolor, 8, R.string.minimum_8_characters_required);
        validate(views.txtlength, 2, R.string.the_length_is_too_short);
        validate(views.txtdiam, 3, R.string.this_value_might_be_invalid);
        validate(views.txtextmin, 3, R.string.this_temperature_is_too_low);
        validate(views.txtextmax, 3, R.string.this_temperature_is_too_low);
        validateBed(views.txtbedmin);
        validateBed(views.txtbedmax);

        views.layoutColor.setEndIconOnClickListener(v -> {
            Integer current = Colors.parse(text(views.txtcolor));
            colorChooser.choose(current == null ? defaults().color : current,
                    chosen -> views.txtcolor.setText(Colors.toHex(chosen)));
        });
        views.btncls.setOnClickListener(v -> dialog.dismiss());
        views.btnread.setOnClickListener(v -> actions.readTag(this::fill));
        views.btnwrite.setOnClickListener(v -> write());
        views.btnfmt.setOnClickListener(v -> actions.confirmFormat());
        views.btnrst.setOnClickListener(v -> {
            fill(defaults());
            actions.toast(R.string.values_reset);
        });
        Dialogs.show(activity, dialog);
    }

    private static TagData defaults() {
        TagData data = new TagData();
        data.material = "PLA";
        data.extruderMin = 190;
        data.extruderMax = 220;
        data.bedMin = 50;
        data.bedMax = 60;
        return data;
    }

    private void fill(TagData data) {
        views.txtsku.setText(data.sku);
        views.txtbrand.setText(data.brand);
        views.txttype.setText(data.material);
        views.txtcolor.setText(Colors.toHex(data.color));
        views.txtextmin.setText(String.valueOf(data.extruderMin));
        views.txtextmax.setText(String.valueOf(data.extruderMax));
        views.txtbedmin.setText(String.valueOf(data.bedMin));
        views.txtbedmax.setText(String.valueOf(data.bedMax));
        views.txtdiam.setText(String.format(Locale.ROOT, "%.2f", data.diameter / 100.0));
        views.txtlength.setText(String.valueOf(data.length));
    }

    private void write() {
        TagData data = collect();
        if (data == null) {
            actions.toast(R.string.invalid_input);
        } else {
            actions.writeTag(data);
        }
    }

    /** Returns null if any field is unusable. */
    private TagData collect() {
        Integer color = Colors.parse(text(views.txtcolor));
        TagData data = new TagData();
        data.sku = text(views.txtsku);
        data.brand = text(views.txtbrand);
        data.material = text(views.txttype);
        if (color == null || data.material.isEmpty()) return null;
        data.color = color;
        try {
            data.extruderMin = Integer.parseInt(text(views.txtextmin));
            data.extruderMax = Integer.parseInt(text(views.txtextmax));
            data.bedMin = Integer.parseInt(text(views.txtbedmin));
            data.bedMax = Integer.parseInt(text(views.txtbedmax));
            data.diameter = (int) Math.round(Double.parseDouble(text(views.txtdiam)) * 100);
            data.length = Integer.parseInt(text(views.txtlength));
        } catch (NumberFormatException e) {
            return null;
        }
        // The diameter field accepts up to 9999, which does not fit the tag once scaled.
        return data.diameter > 0xFFFF ? null : data;
    }

    private void validate(EditText field, int minLength, @StringRes int tooShort) {
        validate(field, text -> text.isEmpty() ? R.string.field_cannot_be_empty
                : text.length() < minLength ? tooShort : 0);
    }

    private void validateBed(EditText field) {
        validate(field, text -> text.isEmpty() ? R.string.field_cannot_be_empty_use_0 : 0);
    }

    private void validate(EditText field, Rule rule) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                int problem = rule.check(s.toString());
                field.setError(problem == 0 ? null : activity.getString(problem));
                field.setTextColor(problem == 0
                        ? ContextCompat.getColor(activity, R.color.text_main) : Color.RED);
            }
        });
    }

    private static String text(EditText field) {
        return field.getText().toString().trim();
    }
}
