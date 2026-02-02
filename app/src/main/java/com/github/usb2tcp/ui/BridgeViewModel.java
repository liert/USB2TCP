package com.github.usb2tcp.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class BridgeViewModel extends ViewModel {
    private final MutableLiveData<Boolean> running = new MutableLiveData<>(false);

    public LiveData<Boolean> isRunning() {
        return running;
    }

    public void setRunning(boolean isRunning) {
        running.postValue(isRunning);
    }
}
