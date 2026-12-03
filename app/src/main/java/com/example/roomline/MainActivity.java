package com.example.roomline;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;

import java.util.ArrayDeque;
import java.util.Deque;

public class MainActivity extends Activity {
    private static final int REQUEST_CAPTURE_PHOTO = 1;
    private static final int REQUEST_SAVE_BLUEPRINT = 2;

    private enum Screen {
        HOME,
        CAPTURE,
        SCALE,
        BLUEPRINT
    }

    private final Deque<Screen> backStack = new ArrayDeque<>();
    private Screen currentScreen = Screen.HOME;
    private String roomName = "Living Room";
    private int wallsCaptured;
    private EditText roomNameInput;
    private EditText referenceWidthInput;
    private EditText cameraDistanceInput;
    private TextView messageText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        render();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CAPTURE_PHOTO) {
            if (resultCode == RESULT_OK) {
                wallsCaptured++;
                render();
            }
            return;
        }

        if (requestCode == REQUEST_SAVE_BLUEPRINT && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            saveBlueprint(data.getData());
        }
    }

    @Override
    public void onBackPressed() {
        if (backStack.isEmpty()) {
            super.onBackPressed();
            return;
        }
        currentScreen = backStack.pop();
        render();
    }

    private void navigate(Screen screen) {
        backStack.push(currentScreen);
        currentScreen = screen;
        render();
    }

    private void render() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(18), dp(24), dp(24));
        page.setBackgroundColor(0xFFFFFFFF);

        TextView brand = text("ROOMLINE", 13, true, 0xFF285B49);
        brand.setLetterSpacing(0.08f);
        page.addView(brand, matchWrap());

        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(22), 0, dp(16));
        scrollView.addView(content);
        page.addView(scrollView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        switch (currentScreen) {
            case HOME:
                renderHome(content);
                break;
            case CAPTURE:
                renderCapture(content);
                break;
            case SCALE:
                renderScale(content);
                break;
            case BLUEPRINT:
                renderBlueprint(content);
                break;
            default:
                throw new IllegalStateException("Unsupported screen: " + currentScreen);
        }

        setContentView(page);
    }

    private void renderHome(LinearLayout content) {
        addTitle(content, "Turn a room into a floor plan");
        addBody(content, "Capture every wall in order, confirm a reference measurement, and view the floor plan.");

        addLabel(content, "Room name");
        roomNameInput = new EditText(this);
        roomNameInput.setSingleLine(true);
        roomNameInput.setText(roomName);
        roomNameInput.setHint("Living Room");
        content.addView(roomNameInput, matchWrap());

        addButton(content, "Start scanning", () -> {
            String enteredName = roomNameInput.getText().toString().trim();
            roomName = enteredName.isEmpty() ? "My Room" : enteredName;
            wallsCaptured = 0;
            navigate(Screen.CAPTURE);
        });
    }

    private void renderCapture(LinearLayout content) {
        addTitle(content, "Wall Capture");
        addBody(content, "Photograph each wall in the room in it's entirety, with an A4 reference sheet opposite the camera, flush with the wall. It is assumed that users will take photos of the wall on their right after each capture, rotating around the room after each picture");

        TextView preview = card("WALL PHOTOS CAPTURED: " + wallsCaptured);
        preview.setGravity(Gravity.CENTER);
        preview.setMinHeight(dp(190));
        content.addView(preview, matchWrap());

        addButton(content, "Take photo", this::capturePhoto);
        Button doneButton = addButton(content, "I'm done", () -> navigate(Screen.SCALE));
        doneButton.setEnabled(wallsCaptured > 0);
    }

    private void renderScale(LinearLayout content) {
        addTitle(content, "Confirm the scale");
        addBody(content, "A standard A4 sheet is 210 mm wide.");

        addLabel(content, "Reference width (millimetres)");
        referenceWidthInput = new EditText(this);
        referenceWidthInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        referenceWidthInput.setSingleLine(true);
        referenceWidthInput.setText("210");
        content.addView(referenceWidthInput, matchWrap());

        addLabel(content, "Camera distance from wall (optional, millimetres)");
        cameraDistanceInput = new EditText(this);
        cameraDistanceInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        cameraDistanceInput.setSingleLine(true);
        cameraDistanceInput.setHint("Leave blank if unknown");
        content.addView(cameraDistanceInput, matchWrap());

        messageText = text("", 13, false, 0xFF9A352C);
        content.addView(messageText, matchWrap());

        addButton(content, "Build floor plan", () -> {
            String widthText = referenceWidthInput.getText().toString().trim();
            try {
                double width = Double.parseDouble(widthText);
                if (width <= 0 || width > 5000) {
                    messageText.setText("Enter a width between 1 and 5,000 mm.");
                    return;
                }
                String distanceText = cameraDistanceInput.getText().toString().trim();
                if (!distanceText.isEmpty()) {
                    try {
                        double distance = Double.parseDouble(distanceText);
                        if (!Double.isFinite(distance) || distance <= 0) {
                            messageText.setText("Enter a positive camera distance, or leave it blank.");
                            return;
                        }
                    } catch (NumberFormatException exception) {
                        messageText.setText("Enter a valid camera distance, or leave it blank.");
                        return;
                    }
                }
                messageText.setText("");
                navigate(Screen.BLUEPRINT);
            } catch (NumberFormatException exception) {
                messageText.setText("Enter a valid reference width.");
            }
        });
    }

    private void renderBlueprint(LinearLayout content) {
        addTitle(content, roomName);
        addBody(content, "Floor plan preview - " + wallsCaptured
                + (wallsCaptured == 1 ? " wall photo" : " wall photos"));

        ImageView plan = new ImageView(this);
        plan.setImageResource(R.drawable.f1_original);
        plan.setAdjustViewBounds(true);
        plan.setScaleType(ImageView.ScaleType.FIT_CENTER);
        content.addView(plan, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(440)));

        addButton(content, "Save as PNG", this::chooseBlueprintSaveLocation);
        addButton(content, "Back to home", this::startAgain);
    }

    private void capturePhoto() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        try {
            startActivityForResult(intent, REQUEST_CAPTURE_PHOTO);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No camera app is available on this device.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void chooseBlueprintSaveLocation() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_TITLE, roomName.replaceAll("[^A-Za-z0-9._-]", "_")
                + "_floor_plan.png");
        try {
            startActivityForResult(intent, REQUEST_SAVE_BLUEPRINT);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "No file-saving app is available on this device.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void saveBlueprint(Uri destination) {
        Bitmap blueprint = BitmapFactory.decodeResource(getResources(), R.drawable.f1_original);
        try {
            OutputStream output = getContentResolver().openOutputStream(destination);
            if (output == null) {
                throw new IOException("Unable to write the PNG file.");
            }
            try (OutputStream closeableOutput = output) {
                if (!blueprint.compress(Bitmap.CompressFormat.PNG, 100, closeableOutput)) {
                    throw new IOException("Unable to write the PNG file.");
                }
            }
            Toast.makeText(this, "Floor plan saved.", Toast.LENGTH_SHORT).show();
        } catch (IOException exception) {
            Toast.makeText(this, "Unable to save the floor plan.",
                    Toast.LENGTH_LONG).show();
        } catch (SecurityException exception) {
            Toast.makeText(this, "Permission was denied while saving the floor plan.",
                    Toast.LENGTH_LONG).show();
        } finally {
            blueprint.recycle();
        }
    }

    private void startAgain() {
        backStack.clear();
        currentScreen = Screen.HOME;
        roomName = "Living Room";
        wallsCaptured = 0;
        render();
    }

    private void addTitle(LinearLayout content, String title) {
        TextView view = text(title, 25, true, 0xFF202C29);
        view.setPadding(0, 0, 0, dp(8));
        content.addView(view, matchWrap());
    }

    private void addBody(LinearLayout content, String body) {
        TextView view = text(body, 15, false, 0xFF5F6A64);
        view.setPadding(0, 0, 0, dp(16));
        content.addView(view, matchWrap());
    }

    private void addLabel(LinearLayout content, String label) {
        TextView view = text(label, 14, true, 0xFF37443D);
        view.setPadding(0, dp(12), 0, dp(4));
        content.addView(view, matchWrap());
    }

    private TextView card(String value) {
        TextView view = text(value, 16, false, 0xFF33443A);
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFFF1F3F0);
        background.setCornerRadius(dp(8));
        view.setBackground(background);
        return view;
    }

    private Button addButton(LinearLayout parent, String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        addSpacedView(parent, button);
        return button;
    }

    private void addSpacedView(LinearLayout parent, View view) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(8);
        parent.addView(view, params);
    }

    private TextView text(String value, int sizeSp, boolean bold, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return view;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
