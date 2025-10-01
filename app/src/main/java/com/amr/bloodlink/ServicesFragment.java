package com.amr.bloodlink;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.image.ops.ResizeOp;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.MappedByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ServicesFragment extends Fragment {

    // Service Cards
    private CardView detectionServiceCard, donorServiceCard, searchServiceCard;

    // Content Views
    private View bloodDetectionContent, donorRegistrationContent, searchDonorsContent;

    // Blood Detection Views
    private ImageView imageView;
    private TextView tvNoImage, tvNoResults;
    private Bitmap selectedBitmap;
    private Interpreter tfliteInterpreter;

    // Donor Registration Views
    private TextInputEditText etDonorName, etCity, etPhone, etEmail, etAddress, etHospital;
    private MaterialAutoCompleteTextView spinnerBloodType;

    // Search Donors Views
    private MaterialAutoCompleteTextView spinnerSearchBloodType;
    private MaterialAutoCompleteTextView etSearchCity;
    private RecyclerView recyclerViewResults;
    private DonorAdapter donorAdapter;

    // Activity Launchers
    private ActivityResultLauncher<Intent> galleryLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;

    // Firebase
    private DatabaseReference databaseDonors;

    // Data
    private List<Donor> searchResults;
    private ArrayAdapter<String> cityAdapter;
    private ArrayList<String> cityList;

    // Current active service
    private String currentActiveService = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_services, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initializeServiceCards(view);
        initializeAllContentViews(view);
        setupServiceClickListeners();
        setupFirebase();
        setupBloodDetection();
        setupDonorRegistration();
        setupSearchDonors();
        loadCitySuggestions();
    }

    private void initializeServiceCards(View view) {
        detectionServiceCard = view.findViewById(R.id.detectionServiceCard);
        donorServiceCard = view.findViewById(R.id.donorServiceCard);
        searchServiceCard = view.findViewById(R.id.searchServiceCard);
    }

    private void initializeAllContentViews(View view) {
        bloodDetectionContent = view.findViewById(R.id.bloodDetectionContent);
        donorRegistrationContent = view.findViewById(R.id.donorRegistrationContent);
        searchDonorsContent = view.findViewById(R.id.searchDonorsContent);

        // Initialize blood detection views
        imageView = bloodDetectionContent.findViewById(R.id.imageView);
        tvNoImage = bloodDetectionContent.findViewById(R.id.tvNoImage);

        // Initialize donor registration views
        etDonorName = donorRegistrationContent.findViewById(R.id.etDonorName);
        etCity = donorRegistrationContent.findViewById(R.id.etCity);
        etPhone = donorRegistrationContent.findViewById(R.id.etPhone);
        etEmail = donorRegistrationContent.findViewById(R.id.etEmail);
        etAddress = donorRegistrationContent.findViewById(R.id.etAddress);
        etHospital = donorRegistrationContent.findViewById(R.id.etHospital);
        spinnerBloodType = donorRegistrationContent.findViewById(R.id.spinnerBloodType);

        // Initialize search donors views
        spinnerSearchBloodType = searchDonorsContent.findViewById(R.id.spinnerSearchBloodType);
        etSearchCity = searchDonorsContent.findViewById(R.id.etSearchCity);
        recyclerViewResults = searchDonorsContent.findViewById(R.id.recyclerViewResults);
        tvNoResults = searchDonorsContent.findViewById(R.id.tvNoResults);
    }

    private void setupServiceClickListeners() {
        detectionServiceCard.setOnClickListener(v -> showServiceContent("detection"));
        donorServiceCard.setOnClickListener(v -> showServiceContent("donor"));
        searchServiceCard.setOnClickListener(v -> showServiceContent("search"));
    }

    private void showServiceContent(String service) {
        // If clicking the same service, hide it
        if (currentActiveService != null && currentActiveService.equals(service)) {
            hideAllContent();
            currentActiveService = null;
            return;
        }

        currentActiveService = service;

        // Hide all content first
        hideAllContent();

        // Show selected service content with animation
        switch (service) {
            case "detection":
                showContentWithAnimation(bloodDetectionContent);
                initializeBloodDetectionContent();
                break;
            case "donor":
                showContentWithAnimation(donorRegistrationContent);
                initializeDonorRegistrationContent();
                break;
            case "search":
                showContentWithAnimation(searchDonorsContent);
                initializeSearchDonorsContent();
                break;
        }
    }

    private void hideAllContent() {
        bloodDetectionContent.setVisibility(View.GONE);
        donorRegistrationContent.setVisibility(View.GONE);
        searchDonorsContent.setVisibility(View.GONE);
    }

    private void showContentWithAnimation(View contentView) {
        contentView.setVisibility(View.VISIBLE);

        // Add slide-down animation
        Animation slideDown = AnimationUtils.loadAnimation(getContext(), R.anim.slide_down);
        contentView.startAnimation(slideDown);
    }

    private void setupFirebase() {
        databaseDonors = FirebaseDatabase.getInstance().getReference("donors");
    }

    private void setupBloodTypeSpinners() {
        String[] bloodTypes = {"Select Blood Type", "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"};

        ArrayAdapter<String> bloodTypeAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                bloodTypes
        );

        spinnerBloodType.setAdapter(bloodTypeAdapter);
        spinnerSearchBloodType.setAdapter(bloodTypeAdapter);

        // Set default selection
        spinnerBloodType.setText("Select Blood Type", false);
        spinnerSearchBloodType.setText("Select Blood Type", false);
    }

    private void initializeBloodDetectionContent() {
        MaterialButton selectFromGalleryButton = bloodDetectionContent.findViewById(R.id.selectFromGalleryButton);
        MaterialButton captureFromCameraButton = bloodDetectionContent.findViewById(R.id.captureFromCameraButton);
        MaterialButton startDetectionButton = bloodDetectionContent.findViewById(R.id.startDetectionButton);

        selectFromGalleryButton.setOnClickListener(v -> openGallery());
        captureFromCameraButton.setOnClickListener(v -> openCamera());
        startDetectionButton.setOnClickListener(v -> startDetection());

        updateImageView();
    }

    private void initializeDonorRegistrationContent() {
        MaterialButton btnSubmit = donorRegistrationContent.findViewById(R.id.btnSubmit);
        setupBloodTypeSpinners();

        btnSubmit.setOnClickListener(v -> submitDonorData());
    }

    private void initializeSearchDonorsContent() {
        MaterialButton btnSearch = searchDonorsContent.findViewById(R.id.btnSearch);

        // Setup RecyclerView
        searchResults = new ArrayList<>();
        donorAdapter = new DonorAdapter(searchResults);
        recyclerViewResults.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewResults.setAdapter(donorAdapter);

        btnSearch.setOnClickListener(v -> searchDonors());
    }

    private void setupBloodDetection() {
        // Load the TFLite model
        try {
            tfliteInterpreter = new Interpreter(loadModelFile());
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "Failed to load model.", Toast.LENGTH_SHORT).show();
        }

        // Register activity results
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == getActivity().RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            try {
                                selectedBitmap = decodeUriToBitmap(imageUri, 1024);
                                updateImageView();
                            } catch (IOException e) {
                                e.printStackTrace();
                                Toast.makeText(getContext(), "Failed to load image.", Toast.LENGTH_SHORT).show();
                            }
                        }
                    }
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == getActivity().RESULT_OK && result.getData() != null) {
                        Bundle extras = result.getData().getExtras();
                        if (extras != null) {
                            selectedBitmap = (Bitmap) extras.get("data");
                            updateImageView();
                        }
                    }
                }
        );
    }

    private void setupDonorRegistration() {
        // Additional setup if needed
    }

    private void setupSearchDonors() {
        cityList = new ArrayList<>();
        cityAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, cityList);
        if (etSearchCity != null) {
            etSearchCity.setAdapter(cityAdapter);
            etSearchCity.setThreshold(1);
        }
    }

    private void loadCitySuggestions() {
        databaseDonors.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Set<String> cities = new HashSet<>();
                for (DataSnapshot donorSnapshot : snapshot.getChildren()) {
                    Donor donor = donorSnapshot.getValue(Donor.class);
                    if (donor != null && donor.city != null && !donor.city.isEmpty()) {
                        String normalizedCity = capitalize(donor.city.trim().toLowerCase());
                        cities.add(normalizedCity);
                    }
                }
                cityList.clear();
                cityList.addAll(cities);
                if (cityAdapter != null) {
                    cityAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(requireContext(), "Failed to load city suggestions", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateImageView() {
        if (selectedBitmap != null) {
            imageView.setImageBitmap(selectedBitmap);
            imageView.setVisibility(View.VISIBLE);
            tvNoImage.setVisibility(View.GONE);
        } else {
            imageView.setVisibility(View.GONE);
            tvNoImage.setVisibility(View.VISIBLE);
        }
    }

    // Blood Detection Methods
    private MappedByteBuffer loadModelFile() throws IOException {
        return FileUtil.loadMappedFile(requireContext(), "trained_model.tflite");
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        galleryLauncher.launch(Intent.createChooser(intent, "Select Picture"));
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(requireActivity().getPackageManager()) != null) {
            cameraLauncher.launch(intent);
        } else {
            Toast.makeText(getContext(), "No camera app found.", Toast.LENGTH_SHORT).show();
        }
    }

    private void startDetection() {
        if (selectedBitmap != null && tfliteInterpreter != null) {
            String resultText = runInference(selectedBitmap);
            Toast.makeText(getContext(), "Detected Blood Group: " + resultText, Toast.LENGTH_LONG).show();
        } else if (selectedBitmap == null) {
            Toast.makeText(getContext(), "Please select or capture an image first.", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(getContext(), "Model not loaded properly.", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap decodeUriToBitmap(Uri uri, int maxDimension) throws IOException {
        InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(inputStream, null, options);
        if (inputStream != null) {
            inputStream.close();
        }

        int scaleFactor = Math.max(options.outWidth / maxDimension, options.outHeight / maxDimension);
        if (scaleFactor < 1) {
            scaleFactor = 1;
        }

        options.inJustDecodeBounds = false;
        options.inSampleSize = scaleFactor;

        inputStream = requireContext().getContentResolver().openInputStream(uri);
        Bitmap bitmap = BitmapFactory.decodeStream(inputStream, null, options);
        if (inputStream != null) {
            inputStream.close();
        }

        return bitmap;
    }

    private String runInference(Bitmap bitmap) {
        try {
            Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, 180, 180, true);
            TensorImage tensorImage = new TensorImage(DataType.FLOAT32);
            tensorImage.load(resizedBitmap);

            ImageProcessor imageProcessor = new ImageProcessor.Builder()
                    .add(new ResizeOp(180, 180, ResizeOp.ResizeMethod.BILINEAR))
                    .build();
            tensorImage = imageProcessor.process(tensorImage);

            TensorBuffer outputBuffer = TensorBuffer.createFixedSize(new int[]{1, 8}, DataType.FLOAT32);
            tfliteInterpreter.run(tensorImage.getBuffer(), outputBuffer.getBuffer());

            float[] probabilities = outputBuffer.getFloatArray();
            int predictedClassIndex = getMaxProbabilityIndex(probabilities);

            String[] classNames = {"A+", "A-", "AB+", "AB-", "B+", "B-", "O+", "O-"};
            return classNames[predictedClassIndex];
        } catch (Exception e) {
            e.printStackTrace();
            return "Error in detection";
        }
    }

    private int getMaxProbabilityIndex(float[] probabilities) {
        int maxIndex = 0;
        float max = probabilities[0];
        for (int i = 1; i < probabilities.length; i++) {
            if (probabilities[i] > max) {
                max = probabilities[i];
                maxIndex = i;
            }
        }
        return maxIndex;
    }

    // Donor Registration Methods
    private void submitDonorData() {
        String donorName = etDonorName.getText() != null ? etDonorName.getText().toString().trim() : "";
        String city = etCity.getText() != null ? etCity.getText().toString().trim() : "";
        String phone = etPhone.getText() != null ? etPhone.getText().toString().trim() : "";
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String address = etAddress.getText() != null ? etAddress.getText().toString().trim() : "";
        String hospital = etHospital.getText() != null ? etHospital.getText().toString().trim() : "";
        String bloodType = spinnerBloodType.getText() != null ? spinnerBloodType.getText().toString() : "";

        if (donorName.isEmpty() || city.isEmpty() || phone.isEmpty() || email.isEmpty() ||
                address.isEmpty() || hospital.isEmpty()) {
            Toast.makeText(getContext(), "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (bloodType.equals("Select Blood Type") || bloodType.isEmpty()) {
            Toast.makeText(getContext(), "Please select a blood type", Toast.LENGTH_SHORT).show();
            return;
        }

        Donor donor = new Donor(donorName, bloodType, city, phone, email, address, hospital);

        String donorId = databaseDonors.push().getKey();
        if (donorId != null) {
            databaseDonors.child(donorId).setValue(donor)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Donor registered successfully", Toast.LENGTH_SHORT).show();
                        clearDonorForm();
                    })
                    .addOnFailureListener(e ->
                            Toast.makeText(getContext(), "Error submitting data", Toast.LENGTH_SHORT).show());
        }
    }

    private void clearDonorForm() {
        if (etDonorName != null) etDonorName.setText("");
        if (etCity != null) etCity.setText("");
        if (etPhone != null) etPhone.setText("");
        if (etEmail != null) etEmail.setText("");
        if (etAddress != null) etAddress.setText("");
        if (etHospital != null) etHospital.setText("");
        if (spinnerBloodType != null) spinnerBloodType.setText("Select Blood Type", false);
    }

    // Search Donors Methods
    private void searchDonors() {
        String selectedBloodType = spinnerSearchBloodType.getText() != null ?
                spinnerSearchBloodType.getText().toString() : "";
        String city = etSearchCity.getText() != null ?
                capitalize(etSearchCity.getText().toString().trim().toLowerCase()) : "";

        if (selectedBloodType.equals("Select Blood Type") || selectedBloodType.isEmpty() || city.isEmpty()) {
            Toast.makeText(getContext(), "Please select a blood type and enter a city", Toast.LENGTH_SHORT).show();
            return;
        }

        searchResults.clear();
        donorAdapter.notifyDataSetChanged();

        databaseDonors.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot donorSnapshot : snapshot.getChildren()) {
                    Donor donor = donorSnapshot.getValue(Donor.class);
                    if (donor != null && donor.bloodType != null && donor.bloodType.equals(selectedBloodType)) {
                        String donorCity = capitalize(donor.city.trim().toLowerCase());
                        int distance = levenshteinDistance(donorCity, city);
                        if (distance <= 2) {
                            searchResults.add(donor);
                        }
                    }
                }

                donorAdapter.notifyDataSetChanged();

                if (searchResults.isEmpty()) {
                    tvNoResults.setVisibility(View.VISIBLE);
                    recyclerViewResults.setVisibility(View.GONE);
                } else {
                    tvNoResults.setVisibility(View.GONE);
                    recyclerViewResults.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(getContext(), "Failed to retrieve data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Helper Methods
    private int levenshteinDistance(String s1, String s2) {
        if (s1 == null || s2 == null) return Integer.MAX_VALUE;

        int len1 = s1.length();
        int len2 = s2.length();

        int[][] dp = new int[len1 + 1][len2 + 1];

        for (int i = 0; i <= len1; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= len2; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= len1; i++) {
            for (int j = 1; j <= len2; j++) {
                int cost = (s1.charAt(i - 1) == s2.charAt(j - 1)) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
            }
        }

        return dp[len1][len2];
    }

    private String capitalize(String input) {
        if (input == null || input.isEmpty()) return input;

        String[] words = input.split("\\s+");
        StringBuilder capitalized = new StringBuilder();
        for (String word : words) {
            if (!word.isEmpty()) {
                capitalized.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1).toLowerCase())
                        .append(" ");
            }
        }
        return capitalized.toString().trim();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (tfliteInterpreter != null) {
            tfliteInterpreter.close();
        }
        if (selectedBitmap != null) {
            selectedBitmap.recycle();
        }
    }

    // Donor Class
    public static class Donor {
        public String donorName, bloodType, city, phone, email, address, hospital;

        public Donor() {
            // Default constructor required for Firebase
        }

        public Donor(String donorName, String bloodType, String city, String phone,
                     String email, String address, String hospital) {
            this.donorName = donorName;
            this.bloodType = bloodType;
            this.city = city;
            this.phone = phone;
            this.email = email;
            this.address = address;
            this.hospital = hospital;
        }
    }

    // Donor Adapter
    private class DonorAdapter extends RecyclerView.Adapter<DonorAdapter.DonorViewHolder> {
        private List<Donor> donors;

        public DonorAdapter(List<Donor> donors) {
            this.donors = donors;
        }

        @NonNull
        @Override
        public DonorViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(android.R.layout.simple_list_item_2, parent, false);
            return new DonorViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull DonorViewHolder holder, int position) {
            Donor donor = donors.get(position);
            holder.text1.setText(donor.donorName + " - " + donor.bloodType);
            holder.text2.setText(donor.hospital + " | " + donor.phone);
        }

        @Override
        public int getItemCount() {
            return donors.size();
        }

        class DonorViewHolder extends RecyclerView.ViewHolder {
            TextView text1, text2;

            public DonorViewHolder(@NonNull View itemView) {
                super(itemView);
                text1 = itemView.findViewById(android.R.id.text1);
                text2 = itemView.findViewById(android.R.id.text2);
            }
        }
    }
}