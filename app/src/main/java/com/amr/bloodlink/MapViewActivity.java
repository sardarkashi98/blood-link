package com.amr.bloodlink;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentActivity;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class MapViewActivity extends FragmentActivity implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_CODE = 100;
    private static final float DEFAULT_ZOOM = 14f;
    private static final int RADIUS = 10000; // in meters
    private static final String TAG = "MapViewActivity";
    private static final String API_KEY = "AIzaSyCLYwWqZ7YXk4GXEUsBVbyF57en07Hdyj8";

    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private Location currentLocation;
    private Polyline currentPolyline;
    private ProgressBar loadingBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map_view);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        loadingBar = findViewById(R.id.loadingBar);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        ImageButton btnCenter = findViewById(R.id.btn_center_location);
        btnCenter.setOnClickListener(v -> {
            if (currentLocation != null) {
                LatLng myLocation = new LatLng(currentLocation.getLatitude(), currentLocation.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(myLocation, DEFAULT_ZOOM));
            }
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }

        mMap.setMyLocationEnabled(true);

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                currentLocation = location;
                LatLng myLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(myLatLng, DEFAULT_ZOOM));
                findNearbyHospitals(location);
            }
        });
    }

    private void findNearbyHospitals(Location location) {
        showLoading(true);
        String url = "https://maps.googleapis.com/maps/api/place/nearbysearch/json" +
                "?location=" + location.getLatitude() + "," + location.getLongitude() +
                "&radius=" + RADIUS + "&type=hospital&key=" + API_KEY;

        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("GET");

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
                reader.close();

                JSONObject json = new JSONObject(response.toString());
                JSONArray results = json.getJSONArray("results");

                runOnUiThread(() -> {
                    try {
                        for (int i = 0; i < results.length(); i++) {
                            JSONObject place = results.getJSONObject(i);
                            JSONObject loc = place.getJSONObject("geometry").getJSONObject("location");
                            String name = place.getString("name");

                            LatLng hospitalLocation = new LatLng(loc.getDouble("lat"), loc.getDouble("lng"));
                            mMap.addMarker(new MarkerOptions()
                                    .position(hospitalLocation)
                                    .title(name)
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
                        }

                        mMap.setOnMarkerClickListener(marker -> {
                            drawRouteToHospital(marker.getPosition());
                            return false;
                        });

                        showLoading(false);

                    } catch (Exception e) {
                        showToast("Failed to display hospitals.");
                        showLoading(false);
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Error fetching hospitals", e);
                showLoading(false);
            }
        }).start();
    }

    private void drawRouteToHospital(LatLng destination) {
        if (currentLocation == null) return;

        showLoading(true);

        String origin = currentLocation.getLatitude() + "," + currentLocation.getLongitude();
        String dest = destination.latitude + "," + destination.longitude;
        String url = "https://maps.googleapis.com/maps/api/directions/json?origin=" + origin +
                "&destination=" + dest + "&key=" + API_KEY;

        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("GET");

                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
                reader.close();

                JSONObject json = new JSONObject(response.toString());
                JSONArray routes = json.getJSONArray("routes");

                if (routes.length() > 0) {
                    JSONArray steps = routes.getJSONObject(0)
                            .getJSONArray("legs").getJSONObject(0)
                            .getJSONArray("steps");

                    List<LatLng> pathPoints = new ArrayList<>();
                    for (int i = 0; i < steps.length(); i++) {
                        JSONObject start = steps.getJSONObject(i).getJSONObject("start_location");
                        JSONObject end = steps.getJSONObject(i).getJSONObject("end_location");
                        pathPoints.add(new LatLng(start.getDouble("lat"), start.getDouble("lng")));
                        pathPoints.add(new LatLng(end.getDouble("lat"), end.getDouble("lng")));
                    }

                    runOnUiThread(() -> {
                        if (currentPolyline != null) currentPolyline.remove();
                        currentPolyline = mMap.addPolyline(new PolylineOptions()
                                .addAll(pathPoints)
                                .width(10)
                                .color(android.graphics.Color.BLUE));
                        showLoading(false);
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Error drawing route", e);
                runOnUiThread(() -> showToast("Failed to draw route."));
                showLoading(false);
            }
        }).start();
    }

    private void showLoading(boolean show) {
        runOnUiThread(() -> loadingBar.setVisibility(show ? View.VISIBLE : View.GONE));
    }

    private void showToast(String message) {
        runOnUiThread(() -> Toast.makeText(MapViewActivity.this, message, Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_CODE &&
                grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            onMapReady(mMap);
        } else {
            showToast("Location permission required.");
        }
    }
}
