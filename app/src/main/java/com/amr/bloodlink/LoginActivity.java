package com.amr.bloodlink;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class LoginActivity extends AppCompatActivity {

    EditText mEmail, mPassword;
    Button mLoginBtn;
    TextView mForgotPassword, mRegisterNow;
    FirebaseAuth fAuth;
    ProgressDialog progressDialog;

    private static final String PREFS_NAME = "AppPrefs";
    private static final String KEY_WAS_IN_BACKGROUND = "wasInBackground";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean wasInBackground = prefs.getBoolean(KEY_WAS_IN_BACKGROUND, false);

        fAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = fAuth.getCurrentUser();

        if (currentUser != null && currentUser.isEmailVerified()) {
            if (!wasInBackground) {
                // Fresh app start (not resumed) → force logout
                fAuth.signOut();
            } else {
                // App resumed from background → go directly to main
                startActivity(new Intent(getApplicationContext(), MainActivity.class));
                finish();
                return;
            }
        }

        setContentView(R.layout.activity_login);

        // Reset flag
        prefs.edit().putBoolean(KEY_WAS_IN_BACKGROUND, false).apply();

        // Match XML IDs
        mEmail = findViewById(R.id.inputEmail);
        mPassword = findViewById(R.id.inputPassword);
        mLoginBtn = findViewById(R.id.loginButton);
        mForgotPassword = findViewById(R.id.forgotPasswordText);
        mRegisterNow = findViewById(R.id.registerText);

        progressDialog = new ProgressDialog(this);

        // Login button click
        mLoginBtn.setOnClickListener(v -> {
            String email = mEmail.getText().toString().trim();
            String password = mPassword.getText().toString().trim();

            if (TextUtils.isEmpty(email)) {
                mEmail.setError("Email is required.");
                return;
            }

            if (TextUtils.isEmpty(password)) {
                mPassword.setError("Password is required.");
                return;
            }

            progressDialog.setMessage("Logging in...");
            progressDialog.setCancelable(false);
            progressDialog.show();

            fAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        progressDialog.dismiss();

                        if (task.isSuccessful()) {
                            FirebaseUser user = fAuth.getCurrentUser();

                            if (user != null) {
                                if (user.isEmailVerified()) {
                                    Toast.makeText(LoginActivity.this, "Login successful!", Toast.LENGTH_SHORT).show();
                                    startActivity(new Intent(getApplicationContext(), MainActivity.class));
                                    finish();
                                } else {
                                    Toast.makeText(LoginActivity.this, "Please verify your email before logging in.", Toast.LENGTH_LONG).show();
                                    fAuth.signOut();
                                }
                            }
                        } else {
                            Toast.makeText(LoginActivity.this, "Authentication failed. Check your email and password.", Toast.LENGTH_LONG).show();
                        }
                    });
        });

        // Forgot password click
        mForgotPassword.setOnClickListener(v -> {
            String email = mEmail.getText().toString().trim();

            if (TextUtils.isEmpty(email)) {
                mEmail.setError("Please enter your registered email first");
                return;
            }

            progressDialog.setMessage("Sending password reset email...");
            progressDialog.setCancelable(false);
            progressDialog.show();

            fAuth.sendPasswordResetEmail(email).addOnCompleteListener(task -> {
                progressDialog.dismiss();
                if (task.isSuccessful()) {
                    Toast.makeText(LoginActivity.this, "Password reset email sent to " + email, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(LoginActivity.this, "Failed to send reset email. Try again.", Toast.LENGTH_LONG).show();
                }
            });
        });

        // Register click → open registration
        mRegisterNow.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
        });
    }
}
