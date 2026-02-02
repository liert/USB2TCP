package com.github.usb2tcp.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.usb2tcp.R;

import java.util.List;

public class LogFragment extends Fragment {
    private LogAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_log, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView list = view.findViewById(R.id.logList);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new LogAdapter();
        list.setAdapter(adapter);

        LogViewModel vm = new ViewModelProvider(requireActivity()).get(LogViewModel.class);
        vm.getLogs().observe(getViewLifecycleOwner(), logs -> onLogsChanged(list, logs));
    }

    private void onLogsChanged(RecyclerView list, List<LogEntry> logs) {
        adapter.submitList(logs);
        if (logs != null && !logs.isEmpty()) {
            list.scrollToPosition(logs.size() - 1);
        }
    }
}
