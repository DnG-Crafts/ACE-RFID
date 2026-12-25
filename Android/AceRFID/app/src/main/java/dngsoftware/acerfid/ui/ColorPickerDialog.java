package dngsoftware.acerfid.ui;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import androidx.annotation.ColorInt;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import com.google.android.flexbox.FlexboxLayout;
import dngsoftware.acerfid.R;
import dngsoftware.acerfid.data.FilamentCatalog;
import dngsoftware.acerfid.data.Settings;
import dngsoftware.acerfid.databinding.PickerDialogBinding;

/** Picks a colour by sliders, gradient, preset, photo or hex code. */
public final class ColorPickerDialog {
    private static final int[] HUES = {
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};

    private final AppCompatActivity activity;
    private final TagActions actions;
    private final Runnable takePhoto;
    private final Consumer<Integer> onSelected;
    @ColorInt private int color;
    private Bitmap photo;

    private PickerDialogBinding views;
    private Dialog dialog;
    private AlertDialog hexDialog;

    public ColorPickerDialog(AppCompatActivity activity, TagActions actions, @ColorInt int color, Runnable takePhoto,
                      Consumer<Integer> onSelected) {
        this.activity = activity;
        this.actions = actions;
        this.color = color;
        this.takePhoto = takePhoto;
        this.onSelected = onSelected;
        show();
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    /** Lays the dialog out again for a new screen size, keeping the colour and photo. */
    public void rebuild() {
        if (hexDialog != null) hexDialog.dismiss();
        dialog.dismiss();
        show();
    }

    public void setPhoto(Bitmap bitmap) {
        photo = bitmap;
        showPhoto();
    }

    private void show() {
        views = PickerDialogBinding.inflate(activity.getLayoutInflater());
        dialog = Dialogs.fullScreen(activity, views.getRoot());

        setUpSliders();
        setUpGradient();
        setUpPresets();
        setUpPhoto();
        setUpSection(views.rgbSlidersHeader, views.rgbSlidersContent, views.rgbSlidersToggleIcon,
                Settings.SHOW_SLIDERS);
        setUpSection(views.gradientPickerHeader, views.gradientPickerContent, views.gradientPickerToggleIcon,
                Settings.SHOW_PICKER);
        setUpSection(views.presetColorsHeader, views.presetColorsContent, views.presetColorsToggleIcon,
                Settings.SHOW_PRESETS);
        setUpSection(views.photoColorHeader, views.photoColorContent, views.photoColorToggleIcon,
                Settings.SHOW_PHOTO);
        views.txtcolor.setOnClickListener(v -> showHexInput());
        views.btncls.setOnClickListener(v -> {
            dialog.dismiss();
            onSelected.accept(color);
        });
        setColor(color);
        Dialogs.show(activity, dialog);
    }

    private void setColor(@ColorInt int newColor) {
        color = newColor;
        views.alphaSlider.setProgress(Color.alpha(newColor));
        views.redSlider.setProgress(Color.red(newColor));
        views.greenSlider.setProgress(Color.green(newColor));
        views.blueSlider.setProgress(Color.blue(newColor));
        views.colorDisplay.setBackgroundColor(newColor);
        views.txtcolor.setText(Colors.toHex(newColor));
        views.txtcolor.setTextColor(Colors.contrasting(newColor));
    }

    private void setUpSliders() {
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                setColor(Color.argb(views.alphaSlider.getProgress(), views.redSlider.getProgress(),
                        views.greenSlider.getProgress(), views.blueSlider.getProgress()));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        views.alphaSlider.setOnSeekBarChangeListener(listener);
        views.redSlider.setOnSeekBarChangeListener(listener);
        views.greenSlider.setOnSeekBarChangeListener(listener);
        views.blueSlider.setOnSeekBarChangeListener(listener);
    }

    /** Hue runs left to right and brightness top to bottom. */
    private void setUpGradient() {
        views.gradientPickerView.setBackground(new LayerDrawable(new Drawable[]{
                new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, HUES),
                new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{Color.TRANSPARENT, Color.BLACK})}));
        pickOnTouch(views.gradientPickerView, (x, y) -> Color.HSVToColor(new float[]{x * 360f, 1f, 1f - y}));
    }

    private void setUpPresets() {
        int size = activity.getResources().getDimensionPixelSize(R.dimen.preset_circle_size);
        int margin = activity.getResources().getDimensionPixelSize(R.dimen.preset_circle_margin);
        for (int preset : FilamentCatalog.PRESET_COLORS) {
            FlexboxLayout.LayoutParams params = new FlexboxLayout.LayoutParams(size, size);
            params.setMargins(margin, margin, margin, margin);
            GradientDrawable circle = (GradientDrawable)
                    AppCompatResources.getDrawable(activity, R.drawable.circle_shape).mutate();
            circle.setColor(preset);
            Button button = new Button(activity);
            button.setLayoutParams(params);
            button.setBackground(circle);
            button.setContentDescription(Colors.toHex(preset));
            button.setOnClickListener(v -> setColor(preset));
            views.presetColorGrid.addView(button);
        }
    }

    private void setUpPhoto() {
        views.clearImage.setOnClickListener(v -> {
            photo = null;
            showPhoto();
        });
        showPhoto();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void showPhoto() {
        ImageView image = views.photoImage;
        views.clearImage.setVisibility(photo == null ? View.GONE : View.VISIBLE);
        if (photo == null) {
            image.setImageResource(R.drawable.camera);
            image.setOnTouchListener(null);
            image.setOnClickListener(v -> takePhoto.run());
            return;
        }
        Bitmap bitmap = photo;
        image.setImageBitmap(bitmap);
        image.setOnClickListener(null);
        // The photo is stretched to fill the view, so positions map directly.
        pickOnTouch(image, (x, y) -> 0xFF000000 | bitmap.getPixel(
                Math.min((int) (x * bitmap.getWidth()), bitmap.getWidth() - 1),
                Math.min((int) (y * bitmap.getHeight()), bitmap.getHeight() - 1)));
    }

    private interface ColorAt {
        /** Both coordinates run from 0 to 1. */
        int get(float x, float y);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void pickOnTouch(View view, ColorAt source) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                // Stop the page from scrolling while a finger is choosing a colour.
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                setColor(source.get(fraction(event.getX(), v.getWidth()), fraction(event.getY(), v.getHeight())));
            } else if (action == MotionEvent.ACTION_UP) {
                v.performClick();
            }
            return true;
        });
    }

    private static float fraction(float position, int size) {
        return size == 0 ? 0 : Math.max(0f, Math.min(1f, position / size));
    }

    private void setUpSection(View header, ViewGroup content, ImageView icon, Settings setting) {
        showSection(content, icon, setting.get(activity));
        header.setOnClickListener(v -> {
            boolean expand = content.getVisibility() != View.VISIBLE;
            setting.set(activity, expand);
            showSection(content, icon, expand);
        });
    }

    private static void showSection(ViewGroup content, ImageView icon, boolean expanded) {
        content.setVisibility(expanded ? View.VISIBLE : View.GONE);
        icon.setImageResource(expanded ? R.drawable.ic_arrow_up : R.drawable.ic_arrow_down);
    }

    private void showHexInput() {
        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setHint(R.string.aarrggbb);
        input.setTextColor(ContextCompat.getColor(activity, R.color.text_main));
        input.setHintTextColor(Color.GRAY);
        input.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        input.setFilters(new InputFilter[]{
                (source, start, end, dest, dstart, dend) ->
                        source.subSequence(start, end).toString().replaceAll("[^0-9a-fA-F]", ""),
                new InputFilter.LengthFilter(8),
                new InputFilter.AllCaps()});
        input.setText(Colors.toHex(color));
        hexDialog = new AlertDialog.Builder(activity, R.style.AlertDialogTheme)
                .setTitle(R.string.enter_hex_color_aarrggbb)
                .setView(input)
                .setPositiveButton(R.string.submit, (d, which) -> {
                    Integer parsed = Colors.parse(input.getText().toString());
                    if (parsed != null) {
                        setColor(parsed);
                    } else {
                        actions.toast(R.string.invalid_hex_code_please_use_aarrggbb_format);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        Dialogs.show(activity, hexDialog);
        int buttonColor = ContextCompat.getColor(activity, R.color.primary_variant);
        hexDialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(buttonColor);
        hexDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(buttonColor);
    }
}
