package com.github.usb2tcp.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.github.usb2tcp.R;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LogAdapter extends RecyclerView.Adapter<LogAdapter.ViewHolder> {
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private List<LogEntry> items = Collections.emptyList();

    public void submitList(List<LogEntry> newItems) {
        items = newItems == null ? Collections.emptyList() : newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_log, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        LogEntry entry = items.get(position);
        String time = timeFormat.format(new Date(entry.getTimestampMs()));
        holder.logText.setText(time + " " + entry.getDirection() + " " + entry.getHex());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView logText;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            logText = itemView.findViewById(R.id.logText);
        }
    }
}
