package com.github.usb2tcp.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LogViewModel extends ViewModel {
    private static final int MAX_ENTRIES = 500;

    private final Object lock = new Object();
    private final ArrayList<LogEntry> buffer = new ArrayList<>();
    private final MutableLiveData<List<LogEntry>> logs = new MutableLiveData<>(Collections.emptyList());

    public LiveData<List<LogEntry>> getLogs() {
        return logs;
    }

    public void append(String direction, String hex) {
        LogEntry entry = new LogEntry(System.currentTimeMillis(), direction, hex);
        synchronized (lock) {
            buffer.add(entry);
            if (buffer.size() > MAX_ENTRIES) {
                buffer.remove(0);
            }
            logs.postValue(new ArrayList<>(buffer));
        }
    }
}
