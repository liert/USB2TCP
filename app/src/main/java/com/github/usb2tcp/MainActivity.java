package com.github.usb2tcp;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.hardware.usb.UsbAccessory;
import android.hardware.usb.UsbManager;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.widget.Toast;
import android.content.Intent;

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

    public static String SERVER_IP = "127.0.0.1";
    public static int SERVER_PORT = 54321;

    private static final String ACTION_USB_PERMISSION = "com.logan.aoa.USB_PERMISSION";
    private PendingIntent mPermissionIntent;

    private UsbManager mUsbManager;
    private ParcelFileDescriptor mFileDescriptor;
    private FileInputStream mUsbIn;
    private FileOutputStream mUsbOut;
    private Socket mSocket;
    private LogViewModel mLogViewModel;
    private BridgeViewModel mBridgeViewModel;
    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                synchronized (this) {
                    UsbAccessory accessory;
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        accessory = intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY, UsbAccessory.class);
                    } else {
                        accessory = (UsbAccessory) intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY);
                    }
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        if (accessory != null) {
                            new Thread(() -> openAndStart(accessory, SERVER_IP, SERVER_PORT)).start();
                        }
                    } else {
                        Log.d(TAG, "用户拒绝了 USB 权限");
                    }
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        mUsbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
        Intent intent = new Intent(ACTION_USB_PERMISSION);
        intent.setPackage(getPackageName());
        mPermissionIntent = PendingIntent.getBroadcast(this, 0, intent,
                PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        mLogViewModel = new ViewModelProvider(this).get(LogViewModel.class);
        mBridgeViewModel = new ViewModelProvider(this).get(BridgeViewModel.class);

        IntentFilter filter = new IntentFilter(ACTION_USB_PERMISSION);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(usbReceiver, filter);
        }

        ViewPager2 pager = findViewById(R.id.pager);
        pager.setAdapter(new MainPagerAdapter(this));
    }

    public void startBridge(String serverIp, int serverPort) {
        try {
            // 获取已插入的遥控器
            UsbAccessory[] accessories = mUsbManager.getAccessoryList();
            if (accessories == null || accessories.length == 0) {
                runOnUiThread(() -> Toast.makeText(this, "未发现遥控器", Toast.LENGTH_SHORT).show());
                return;
            }

            SERVER_IP = serverIp;
            SERVER_PORT = serverPort;

            UsbAccessory accessory = accessories[0];

            if (!mUsbManager.hasPermission(accessory)) {
                // 没权限，发起系统弹窗请求
                synchronized (mPermissionIntent) {
                    mUsbManager.requestPermission(accessory, mPermissionIntent);
                }
            } else {
                new Thread(() -> openAndStart(accessory, serverIp, serverPort)).start();
            }
        } catch (Exception e) {
            Log.e(TAG, "错误: " + e.getMessage());
            runOnUiThread(() -> Toast.makeText(this, "启动失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    private synchronized void openAndStart(UsbAccessory accessory, String serverIp, int serverPort) {
        try {
            if (mBridgeViewModel.isRunning().getValue() != null && mBridgeViewModel.isRunning().getValue()) {
                stopBridge();
            }

            mFileDescriptor = mUsbManager.openAccessory(accessory);
            if (mFileDescriptor == null)
                return;

            mUsbIn = new FileInputStream(mFileDescriptor.getFileDescriptor());
            mUsbOut = new FileOutputStream(mFileDescriptor.getFileDescriptor());

            // 2. 连接电脑 Socket
            Socket socket = new Socket(serverIp, serverPort);
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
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
        } catch (Exception e) {
            Log.e(TAG, "错误: " + e.getMessage());
            runOnUiThread(() -> Toast.makeText(this, "启动失败: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    public synchronized void stopBridge() {
        // 1. 先关 Socket，触发 bridgeStream 里的 IOException 从而退出循环
        closeQuietly(mSocket);
        // 2. 再关 USB 流
        closeQuietly(mUsbIn);
        closeQuietly(mUsbOut);
        // 3. 最后释放句柄
        closeQuietly(mFileDescriptor);

        mSocket = null;
        mFileDescriptor = null;

        runOnUiThread(() -> mBridgeViewModel.setRunning(false));
    }

    private void bridgeStream(InputStream in, OutputStream out, String direction) {
        byte[] buffer = new byte[16384];
        int len;
        try {
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
                out.flush();
                appendLog(direction, buffer, len);
            }
        } catch (IOException e) {
            Log.e(TAG, direction + " 断开");
            runOnUiThread(() -> mBridgeViewModel.setRunning(false));
        }
    }

    private void appendLog(String direction, byte[] data, int len) {
        if (len > 500)
            return;
        String hex = bytesToHex(data, len);
        mLogViewModel.append(direction, hex);
    }

    private static String bytesToHex(byte[] data, int len) {
        StringBuilder sb = new StringBuilder(len * 3);
        for (int i = 0; i < len; i++) {
            int v = data[i] & 0xFF;
            if (i > 0)
                sb.append(' ');
            sb.append(HEX[v >>> 4]).append(HEX[v & 0x0F]);
        }
        return sb.toString();
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null)
            return;
        try {
            closeable.close();
        } catch (Exception ignored) {
            // Ignore close failures.
        }
    }
}