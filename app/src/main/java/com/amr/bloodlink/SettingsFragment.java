package com.amr.bloodlink;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.io.IOException;

public class SettingsFragment extends Fragment {

    private static final int PICK_IMAGE_REQUEST = 1;
    private FirebaseAuth mAuth;
    private FirebaseUser user;
    private ProgressDialog progressDialog;

    private LinearLayout editProfileSection, changePasswordSection;
    private EditText editUsernameEditText, editPasswordEditText;
    private Button saveProfileButton, savePasswordButton;
    private TextView usernameTextView, editProfileTextView, changePasswordTextView;
    private TextView openChatbotTextView, openMapViewTextView;
    private TextView languageTextView, contactEmailTextView, contactWhatsAppTextView;

    private ImageView profileImageView;
    private Animation slideDown, slideUp;

    private Activity activity;

    public SettingsFragment() {
        // Required empty public constructor
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_settings, container, false);
        activity = getActivity();

        mAuth = FirebaseAuth.getInstance();
        user = mAuth.getCurrentUser();

        progressDialog = new ProgressDialog(activity);
        progressDialog.setCancelable(false);

        slideDown = AnimationUtils.loadAnimation(activity, R.anim.setting_animation_slide_down);
        slideUp = AnimationUtils.loadAnimation(activity, R.anim.setting_animation_slide_up);

        // Initialize UI elements
        editProfileSection = root.findViewById(R.id.editProfileSection);
        changePasswordSection = root.findViewById(R.id.changePasswordSection);
        editUsernameEditText = root.findViewById(R.id.editUsernameEditText);
        editPasswordEditText = root.findViewById(R.id.editPasswordEditText);
        saveProfileButton = root.findViewById(R.id.saveProfileButton);
        savePasswordButton = root.findViewById(R.id.savePasswordButton);
        editProfileTextView = root.findViewById(R.id.editProfileTextView);
        changePasswordTextView = root.findViewById(R.id.changePasswordTextView);
        openChatbotTextView = root.findViewById(R.id.openChatbotTextView);
        openMapViewTextView = root.findViewById(R.id.openMapViewTextView);
        usernameTextView = root.findViewById(R.id.usernameTextView);
        languageTextView = root.findViewById(R.id.languageTextView);
        contactEmailTextView = root.findViewById(R.id.contactEmailTextView);
        contactWhatsAppTextView = root.findViewById(R.id.contactWhatsAppTextView);

        profileImageView = root.findViewById(R.id.profileCircleImageView);

        // Load display name
        if (user != null && user.getDisplayName() != null) {
            usernameTextView.setText(user.getDisplayName());
        } else {
            usernameTextView.setText("User");
        }

        // Edit Profile Section Toggle
        editProfileTextView.setOnClickListener(v -> {
            toggleVisibility(editProfileSection);
            if (changePasswordSection.getVisibility() == View.VISIBLE) {
                changePasswordSection.startAnimation(slideUp);
                changePasswordSection.setVisibility(View.GONE);
            }
        });

        // Change Password Section Toggle
        changePasswordTextView.setOnClickListener(v -> {
            toggleVisibility(changePasswordSection);
            if (editProfileSection.getVisibility() == View.VISIBLE) {
                editProfileSection.startAnimation(slideUp);
                editProfileSection.setVisibility(View.GONE);
            }
        });

        // Save Username & Update Firebase Display Name
        saveProfileButton.setOnClickListener(v -> {
            String newUsername = editUsernameEditText.getText().toString().trim();
            if (!newUsername.isEmpty() && user != null) {
                usernameTextView.setText(newUsername);

                UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                        .setDisplayName(newUsername)
                        .build();

                user.updateProfile(profileUpdates)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                Toast.makeText(activity, "Profile updated successfully", Toast.LENGTH_SHORT).show();
                                FirebaseUser updatedUser = FirebaseAuth.getInstance().getCurrentUser();
                                if (updatedUser != null) {
                                    usernameTextView.setText(updatedUser.getDisplayName());
                                }
                                editUsernameEditText.setText("");
                                editProfileSection.startAnimation(slideUp);
                                editProfileSection.setVisibility(View.GONE);
                            } else {
                                Toast.makeText(activity, "Failed to update Firebase display name", Toast.LENGTH_SHORT).show();
                            }
                        });
            } else {
                Toast.makeText(activity, "Please enter a username", Toast.LENGTH_SHORT).show();
            }
        });

        // Save Password
        savePasswordButton.setOnClickListener(v -> {
            String newPassword = editPasswordEditText.getText().toString().trim();
            if (!newPassword.isEmpty() && user != null) {
                if (newPassword.length() < 6) {
                    Toast.makeText(activity, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                    return;
                }

                progressDialog.setMessage("Updating password...");
                progressDialog.show();

                user.updatePassword(newPassword).addOnCompleteListener(task -> {
                    progressDialog.dismiss();
                    if (task.isSuccessful()) {
                        Toast.makeText(activity, "Password updated!", Toast.LENGTH_SHORT).show();
                        changePasswordSection.startAnimation(slideUp);
                        changePasswordSection.setVisibility(View.GONE);
                    } else {
                        Toast.makeText(activity, "Error: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            } else {
                Toast.makeText(activity, "Please enter a password", Toast.LENGTH_SHORT).show();
            }
        });

        // Open Chatbot Activity
        openChatbotTextView.setOnClickListener(v ->
                startActivity(new Intent(activity, ChatBotActivity.class)));

        // Open Map View Activity
        openMapViewTextView.setOnClickListener(v ->
                startActivity(new Intent(activity, MapViewActivity.class)));

        // Language Settings
        languageTextView.setOnClickListener(v ->
                Toast.makeText(activity, "Language settings clicked", Toast.LENGTH_SHORT).show());

        // Contact via Email
        contactEmailTextView.setOnClickListener(v -> {
            Intent emailIntent = new Intent(Intent.ACTION_SEND);
            emailIntent.setType("message/rfc822");
            emailIntent.putExtra(Intent.EXTRA_EMAIL, new String[]{"uw-21-ai-bs-042@student.uow.edu.pk"});
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "Support Request");
            emailIntent.putExtra(Intent.EXTRA_TEXT, "Hi, I need help with...");
            try {
                startActivity(Intent.createChooser(emailIntent, "Send email via..."));
            } catch (android.content.ActivityNotFoundException ex) {
                Toast.makeText(activity, "No email clients installed.", Toast.LENGTH_SHORT).show();
            }
        });

        // Contact via WhatsApp
        contactWhatsAppTextView.setOnClickListener(v -> {
            String phoneNumber = "+923435933472";
            String url = "https://api.whatsapp.com/send?phone=" + phoneNumber;
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            startActivity(intent);
        });

        // Set Profile Image Click Listener
        profileImageView.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(activity, android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(activity,
                        new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},
                        PICK_IMAGE_REQUEST);
            } else {
                openImageChooser();
            }
        });

        return root;
    }

    // Method to open image chooser (Gallery)
    private void openImageChooser() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_IMAGE_REQUEST);
    }

    // Handling the result of image selection
    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            Uri imageUri = data.getData();
            try {
                Bitmap bitmap = MediaStore.Images.Media.getBitmap(activity.getContentResolver(), imageUri);
                profileImageView.setImageBitmap(bitmap);
            } catch (IOException e) {
                e.printStackTrace();
                Toast.makeText(activity, "Failed to load image", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void toggleVisibility(View view) {
        if (view.getVisibility() == View.VISIBLE) {
            view.startAnimation(slideUp);
            view.setVisibility(View.GONE);
        } else {
            view.startAnimation(slideDown);
            view.setVisibility(View.VISIBLE);
        }
    }
}
