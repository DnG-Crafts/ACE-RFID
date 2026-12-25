package dngsoftware.acerfid;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Opens the app when a tag is scanned from outside it. Kept separate from {@link MainActivity} so
 * the "Launch APP" setting can disable it. Reader mode reports the tag again once the app is open.
 */
public class LaunchActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
