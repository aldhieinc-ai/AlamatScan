package de.schliweb.makeacopy.address;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

/** AlamatScan V1 result screen: immutable raw OCR + one editable four-line output. */
public final class AlamatScanResultActivity extends AppCompatActivity {
  public static final String EXTRA_RAW_OCR = "alamat.raw_ocr";
  public static final String EXTRA_NORMALIZED = "alamat.normalized";
  public static final String EXTRA_REVIEW_NOTE = "alamat.review_note";
  private EditText normalized;

  @Override protected void onCreate(@Nullable Bundle state) {
    super.onCreate(state);
    String raw = getIntent().getStringExtra(EXTRA_RAW_OCR);
    if (raw == null) raw = "";
    String initial = state != null ? state.getString(EXTRA_NORMALIZED)
        : getIntent().getStringExtra(EXTRA_NORMALIZED);
    if (initial == null) initial = "";
    getSupportActionBarSafe();

    int pad = dp(18);
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(pad, pad, pad, pad);
    ScrollView scroll = new ScrollView(this);
    scroll.addView(content);
    setContentView(scroll);

    TextView title = new TextView(this);
    title.setText("Hasil pemindaian");
    title.setTextSize(22);
    title.setPadding(0, 0, 0, dp(16));
    content.addView(title);

    addLabel(content, "Raw OCR output");
    EditText rawBox = new EditText(this);
    rawBox.setText(raw);
    rawBox.setMinLines(5);
    rawBox.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
    rawBox.setTextIsSelectable(true);
    rawBox.setFocusable(false);
    rawBox.setKeyListener(null);
    content.addView(rawBox, matchWrap());
    Button copyRaw = new Button(this);
    copyRaw.setText("Copy raw OCR");
    copyRaw.setOnClickListener(v -> copy("Raw OCR", rawBox.getText().toString()));
    content.addView(copyRaw, matchWrap());

    addLabel(content, "Normalized output");
    normalized = new EditText(this);
    normalized.setText(initial);
    normalized.setMinLines(7);
    normalized.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
    normalized.setHint("Name\nContact\nMain address\nSecond address");
    content.addView(normalized, matchWrap());

    String reviewNote = getIntent().getStringExtra(EXTRA_REVIEW_NOTE);
    if (reviewNote != null && !reviewNote.isEmpty()) {
      TextView reviewStatus = new TextView(this);
      reviewStatus.setText(reviewNote);
      reviewStatus.setTextSize(12);
      reviewStatus.setPadding(0, dp(6), 0, dp(6));
      content.addView(reviewStatus, matchWrap());
    }

    Button copyAll = new Button(this);
    copyAll.setText("Copy normalized output");
    copyAll.setOnClickListener(v -> copy("Normalized output", normalized.getText().toString()));
    content.addView(copyAll, matchWrap());
  }

  private void getSupportActionBarSafe() {
    if (getSupportActionBar() != null) getSupportActionBar().setTitle("AlamatScan");
  }
  private void addLabel(LinearLayout parent, String value) {
    TextView label = new TextView(this);
    label.setText(value); label.setTextSize(16); label.setPadding(0, dp(12), 0, dp(4));
    parent.addView(label, matchWrap());
  }
  private LinearLayout.LayoutParams matchWrap() {
    return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
  }
  private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
  private void copy(String label, String value) {
    ClipboardManager manager=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
    manager.setPrimaryClip(ClipData.newPlainText(label, value));
    Toast.makeText(this, label + " copied", Toast.LENGTH_SHORT).show();
  }
  @Override protected void onSaveInstanceState(Bundle out) {
    out.putString(EXTRA_NORMALIZED, normalized == null ? "" : normalized.getText().toString());
    super.onSaveInstanceState(out);
  }
}