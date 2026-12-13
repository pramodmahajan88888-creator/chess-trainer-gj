package com.example.chesstrainer;

import androidx.activity.ComponentActivity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.util.Base64;
import androidx.core.app.ActivityCompat;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Build;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.Set;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;

public class MainActivity extends ComponentActivity {
    private static final int BT_PERMISSION_REQUEST = 701;
    private static final UUID CHESS_UUID = UUID.fromString("a7c4b710-5d4a-4b81-9d5e-2c3e7a1b0f11");
    private BluetoothAdapter bluetooth;
    private BluetoothSocket activeSocket;
    private BluetoothServerSocket serverSocket;
    private Thread connectionThread;
    private volatile boolean btRunning = false;
    private static final String FILE_NAME = "chess-trainer-backup.json";
    private static final String RELATIVE_PATH = "Download/ChessTrainer/";
    private WebView web;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        qrLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() == null) { jsEvent("onChessBluetoothStatus", "QR scan cancelled"); return; }
            jsEvent("onChessQrScanned", result.getContents());
        });
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.getSettings().setAllowContentAccess(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new BackupBridge(), "AndroidBackup");
        bluetooth = BluetoothAdapter.getDefaultAdapter();
        web.addJavascriptInterface(new BluetoothBridge(), "AndroidChess");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private boolean hasBtPermissions() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            && checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            && checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED;
    }
    private void askBtPermissions() {
        if (Build.VERSION.SDK_INT >= 31) requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_ADVERTISE}, BT_PERMISSION_REQUEST);
    }
    private void jsEvent(String function, String value) {
        String safe = org.json.JSONObject.quote(value == null ? "" : value);
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window." + function + " && window." + function + "(" + safe + ")", null); });
    }
    private synchronized void closeBluetooth() {
        btRunning = false;
        try { if (activeSocket != null) activeSocket.close(); } catch (Exception ignored) {}
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        activeSocket = null; serverSocket = null;
        if (connectionThread != null) connectionThread.interrupt();
        connectionThread = null;
        jsEvent("onChessBluetoothStatus", "Disconnected");
    }
    private void listenSocket(BluetoothSocket socket) {
        synchronized (this) { try { if (activeSocket != null) activeSocket.close(); } catch (Exception ignored) {} activeSocket = socket; btRunning = true; }
        jsEvent("onChessBluetoothStatus", "Connected");
        connectionThread = new Thread(() -> {
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while (btRunning && (line = reader.readLine()) != null) jsEvent("onChessBluetoothMessage", line);
            } catch (Exception ignored) { }
            runOnUiThread(() -> closeBluetooth());
        }, "ChessBluetoothReader");
        connectionThread.start();
    }
    private class BluetoothBridge {
        @android.webkit.JavascriptInterface public String status() { return activeSocket != null && activeSocket.isConnected() ? "Connected" : "Disconnected"; }
        @android.webkit.JavascriptInterface public void requestPermissions() { if (!hasBtPermissions()) askBtPermissions(); }
        @android.webkit.JavascriptInterface public void startHost() {
            if (bluetooth == null) { jsEvent("onChessBluetoothStatus", "Bluetooth is not supported on this phone"); return; }
            if (!hasBtPermissions()) { askBtPermissions(); jsEvent("onChessBluetoothStatus", "Allow Bluetooth permissions, then tap Host again"); return; }
            if (!bluetooth.isEnabled()) { startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); jsEvent("onChessBluetoothStatus", "Turn Bluetooth on, then tap Host again"); return; }
            try {
                startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300));
                closeBluetooth();
                connectionThread = new Thread(() -> {
                    try {
                        serverSocket = bluetooth.listenUsingRfcommWithServiceRecord("ChessTrainer", CHESS_UUID);
                        jsEvent("onChessBluetoothStatus", "Waiting for opponent… keep this screen open");
                        BluetoothSocket socket = serverSocket.accept();
                        if (socket != null) listenSocket(socket);
                    } catch (Exception e) { jsEvent("onChessBluetoothStatus", "Host error: " + e.getMessage()); }
                }, "ChessBluetoothHost"); connectionThread.start();
            } catch (Exception e) { jsEvent("onChessBluetoothStatus", "Could not start host: " + e.getMessage()); }
        }
        @android.webkit.JavascriptInterface public void connect(String address) {
            if (bluetooth == null) { jsEvent("onChessBluetoothStatus", "Bluetooth is not supported"); return; }
            if (!hasBtPermissions()) { askBtPermissions(); jsEvent("onChessBluetoothStatus", "Allow Bluetooth permissions, then try again"); return; }
            if (address == null || !BluetoothAdapter.checkBluetoothAddress(address)) { jsEvent("onChessBluetoothStatus", "Invalid Bluetooth address in QR code"); return; }
            closeBluetooth();
            connectionThread = new Thread(() -> {
                try {
                    BluetoothDevice device = bluetooth.getRemoteDevice(address);
                    BluetoothSocket socket = device.createRfcommSocketToServiceRecord(CHESS_UUID);
                    socket.connect(); listenSocket(socket);
                } catch (Exception e) { jsEvent("onChessBluetoothStatus", "Connection failed. Pair both phones in Android Bluetooth settings first. " + e.getMessage()); }
            }, "ChessBluetoothClient"); connectionThread.start();
        }
        @android.webkit.JavascriptInterface public void sendMove(String from, String to, String promotion) {
            try {
                if (activeSocket == null || !activeSocket.isConnected()) return;
                org.json.JSONObject obj = new org.json.JSONObject(); obj.put("type", "move"); obj.put("from", from); obj.put("to", to); obj.put("promotion", promotion == null ? "q" : promotion);
                activeSocket.getOutputStream().write((obj.toString() + "\n").getBytes(StandardCharsets.UTF_8)); activeSocket.getOutputStream().flush();
            } catch (Exception e) { jsEvent("onChessBluetoothStatus", "Move send failed: " + e.getMessage()); }
        }
        @android.webkit.JavascriptInterface public void stop() { closeBluetooth(); }
        @android.webkit.JavascriptInterface public void connectByName(String encodedName) {
            if (bluetooth == null || !hasBtPermissions()) { askBtPermissions(); jsEvent("onChessBluetoothStatus", "Allow Bluetooth permissions first"); return; }
            try {
                String wanted = new String(Base64.decode(encodedName, Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8);
                Set<BluetoothDevice> paired = bluetooth.getBondedDevices(); BluetoothDevice match = null;
                for (BluetoothDevice d : paired) if (wanted.equals(d.getName())) { if (match != null) { jsEvent("onChessBluetoothStatus", "More than one paired phone has this name. Rename one phone in Bluetooth settings."); return; } match = d; }
                if (match == null) { jsEvent("onChessBluetoothStatus", "Phone not paired yet. Pair with '" + wanted + "' in Android Bluetooth settings, then scan the QR again."); return; }
                final BluetoothDevice target = match; closeBluetooth();
                connectionThread = new Thread(() -> { try { BluetoothSocket socket = target.createRfcommSocketToServiceRecord(CHESS_UUID); socket.connect(); listenSocket(socket); }
                    catch (Exception e) { jsEvent("onChessBluetoothStatus", "Connection failed: " + e.getMessage()); } }, "ChessBluetoothClient"); connectionThread.start();
            } catch (Exception e) { jsEvent("onChessBluetoothStatus", "Could not read QR invite: " + e.getMessage()); }
        }
        @android.webkit.JavascriptInterface public String invitePayload() {
            if (bluetooth == null) return "ERROR|Bluetooth unavailable";
            if (!hasBtPermissions()) { askBtPermissions(); return "ERROR|Bluetooth permission required"; }
            try { String name = bluetooth.getName(); if (name == null || name.trim().isEmpty()) name = "Chess Trainer";
                String encoded = Base64.encodeToString(name.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                return "CHESSTRAINER|1|" + encoded;
            } catch (Exception e) { return "ERROR|" + e.getMessage(); }
        }
        @android.webkit.JavascriptInterface public String makeQr(String payload) {
            try { BitMatrix matrix = new MultiFormatWriter().encode(payload, BarcodeFormat.QR_CODE, 480, 480); Bitmap bmp = Bitmap.createBitmap(480,480,Bitmap.Config.RGB_565);
                for(int y=0;y<480;y++) for(int x=0;x<480;x++) bmp.setPixel(x,y,matrix.get(x,y)?0xff000000:0xffffffff);
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.PNG,100,out); return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            } catch(Exception e) { return ""; }
        }
        @android.webkit.JavascriptInterface public void scanQr() {
            runOnUiThread(() -> {
                if (checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { MainActivity.this.requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 702); jsEvent("onChessBluetoothStatus", "Allow camera permission, then tap Scan QR again"); return; }
                ScanOptions options = new ScanOptions(); options.setDesiredBarcodeFormats(ScanOptions.QR_CODE); options.setPrompt("Scan your opponent's Chess Trainer QR code"); options.setBeepEnabled(false); options.setOrientationLocked(false); options.setBarcodeImageEnabled(false); qrLauncher.launch(options);
            });
        }
    }
    private androidx.activity.result.ActivityResultLauncher<ScanOptions> qrLauncher;

    private class BackupBridge {
        @JavascriptInterface public synchronized String loadBackup() {
            try {
                Uri uri = findBackup();
                if (uri == null) return "";
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) return "";
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    return out.toString("UTF-8");
                }
            } catch (Exception e) { return ""; }
        }

        @JavascriptInterface public synchronized boolean saveBackup(String json) {
            if (json == null || json.length() > 20_000_000) return false;
            Uri uri = null;
            try {
                uri = findBackup();
                if (uri == null) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME);
                    values.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH);
                    values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                }
                if (uri == null) return false;
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) return false;
                    out.write(json.getBytes(StandardCharsets.UTF_8)); out.flush();
                }
                ContentValues done = new ContentValues(); done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                return true;
            } catch (Exception e) { return false; }
        }
    }

    private Uri findBackup() {
        String[] projection = { MediaStore.MediaColumns._ID };
        String selection = MediaStore.MediaColumns.DISPLAY_NAME + "=? AND " + MediaStore.MediaColumns.RELATIVE_PATH + "=?";
        try (Cursor c = getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, new String[]{FILE_NAME, RELATIVE_PATH}, null)) {
            if (c != null && c.moveToFirst()) return Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getString(0));
        } catch (Exception ignored) { }
        return null;
    }

    @Override protected void onDestroy() { closeBluetooth(); super.onDestroy(); }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
