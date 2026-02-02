package com.github.usb2tcp.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.github.usb2tcp.MainActivity;
import com.github.usb2tcp.R;

public class MainFragment extends Fragment {
    private boolean isRunning;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_main, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText ipEdit = view.findViewById(R.id.eIP);
        EditText portEdit = view.findViewById(R.id.ePort);
        Button startButton = view.findViewById(R.id.bStart);
        ipEdit.setText(MainActivity.DEFAULT_SERVER_IP);
        portEdit.setText(String.valueOf(MainActivity.DEFAULT_SERVER_PORT));

        BridgeViewModel bridgeViewModel = new ViewModelProvider(requireActivity()).get(BridgeViewModel.class);
        bridgeViewModel.isRunning().observe(getViewLifecycleOwner(), running -> {
            isRunning = Boolean.TRUE.equals(running);
            startButton.setText(isRunning ? "停止" : "开始");
            ipEdit.setEnabled(!isRunning);
            portEdit.setEnabled(!isRunning);
        });

        startButton.setOnClickListener(v -> {
            if (isRunning) {
                ((MainActivity) requireActivity()).stopBridge();
                return;
            }
            String ip = ipEdit.getText().toString().trim();
            String portText = portEdit.getText().toString().trim();
            if (ip.isEmpty()) {
                Toast.makeText(requireContext(), "请输入 IP", Toast.LENGTH_SHORT).show();
                return;
            }
            int port;
            try {
                port = Integer.parseInt(portText);
            } catch (NumberFormatException e) {
                Toast.makeText(requireContext(), "端口格式不正确", Toast.LENGTH_SHORT).show();
                return;
            }
            new Thread(() -> ((MainActivity) requireActivity()).startBridge(ip, port)).start();
        });
    }
}
