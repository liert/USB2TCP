package com.github.usb2tcp;

import android.content.Context;
import android.hardware.usb.UsbAccessory;
import android.hardware.usb.UsbManager;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.widget.ViewPager2;

import com.github.usb2tcp.ui.BridgeViewModel;
import com.github.usb2tcp.ui.LogViewModel;
import com.github.usb2tcp.ui.MainPagerAdapter;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "AOA_Bridge";
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    public static final String DEFAULT_SERVER_IP = "10.30.1.245";
    public static final int DEFAULT_SERVER_PORT = 54321;

    private UsbManager mUsbManager;
    private ParcelFileDescriptor mFileDescriptor;
    private FileInputStream mUsbIn;
    private FileOutputStream mUsbOut;
    private Socket mSocket;
    private LogViewModel mLogViewModel;
    private BridgeViewModel mBridgeViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        mUsbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
        mLogViewModel = new ViewModelProvider(this).get(LogViewModel.class);
        mBridgeViewModel = new ViewModelProvider(this).get(BridgeViewModel.class);

        ViewPager2 pager = findViewById(R.id.pager);
        pager.setAdapter(new MainPagerAdapter(this));
    }

    public void startBridge(String serverIp, int serverPort) {
        try {
            // 1. 获取已插入的遥控器
            UsbAccessory[] accessories = mUsbManager.getAccessoryList();
            if (accessories == null || accessories.length == 0) {
                runOnUiThread(() -> Toast.makeText(this, "未发现遥控器", Toast.LENGTH_SHORT).show());
                return;
            }

            mFileDescriptor = mUsbManager.openAccessory(accessories[0]);
            if (mFileDescriptor == null) return;

            mUsbIn = new FileInputStream(mFileDescriptor.getFileDescriptor());
            mUsbOut = new FileOutputStream(mFileDescriptor.getFileDescriptor());

            // 2. 连接电脑 Socket
            Socket socket = new Socket(serverIp, serverPort);
            mSocket = socket;
            InputStream socketIn = socket.getInputStream();
            OutputStream socketOut = socket.getOutputStream();

            Log.d(TAG, "连接已建立，开始透传...");
            runOnUiThread(() -> {
                mBridgeViewModel.setRunning(true);
                Toast.makeText(this, "已成功开启", Toast.LENGTH_SHORT).show();
            });

            // 3. 开启两个方向的转发线程
            new Thread(() -> bridgeStream(mUsbIn, socketOut, "TX")).start();
            new Thread(() -> bridgeStream(socketIn, mUsbOut, "RX")).start();
//            new Thread(() -> bridgeStream(socketIn, null, "RX")).start();

        } catch (Exception e) {
            Log.e(TAG, "错误: " + e.getMessage());
            runOnUiThread(() -> Toast.makeText(this, "启动失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    public void stopBridge() {
        closeQuietly(mUsbIn);
        closeQuietly(mUsbOut);
        closeQuietly(mFileDescriptor);
        closeQuietly(mSocket);
        runOnUiThread(() -> {
            mBridgeViewModel.setRunning(false);
            Toast.makeText(this, "已停止", Toast.LENGTH_SHORT).show();
        });
    }

    private void bridgeStream(InputStream in, OutputStream out, String direction) {
        byte[] buffer = new byte[16384];
        int len;
        try {
            while ((len = in.read(buffer)) != -1) {
//                out.write(buffer, 0, len);
//                out.flush();
                appendLog(direction, buffer, len);
            }
        } catch (IOException e) {
            Log.e(TAG, direction + " 断开");
            runOnUiThread(() -> mBridgeViewModel.setRunning(false));
        }
    }

    private void appendLog(String direction, byte[] data, int len) {
        String hex = bytesToHex(data, len);
        mLogViewModel.append(direction, hex);
    }

    private static String bytesToHex(byte[] data, int len) {
        StringBuilder sb = new StringBuilder(len * 3);
        for (int i = 0; i < len; i++) {
            int v = data[i] & 0xFF;
            if (i > 0) sb.append(' ');
            sb.append(HEX[v >>> 4]).append(HEX[v & 0x0F]);
        }
        return sb.toString();
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception ignored) {
            // Ignore close failures.
        }
    }
}