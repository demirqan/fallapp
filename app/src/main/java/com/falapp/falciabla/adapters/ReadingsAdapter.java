package com.falapp.falciabla.adapters;

import android.content.Context;
import android.content.res.Resources;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import com.falapp.falciabla.R;
import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.utils.DatabaseHelper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReadingsAdapter extends RecyclerView.Adapter<ReadingsAdapter.ReadingViewHolder> {
    private final Context context;
    private List<FortuneReading> readings;
    private final DatabaseHelper dbHelper;
    private final ReadingClickListener clickListener;
    private final Map<Integer, CountDownTimer> countDownTimers = new HashMap<>();

    public ReadingsAdapter(Context context, List<FortuneReading> readings,
                           DatabaseHelper dbHelper, ReadingClickListener clickListener) {
        this.context = context;
        this.readings = readings;
        this.dbHelper = dbHelper;
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ReadingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_reading, parent, false);
        return new ReadingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReadingViewHolder holder, int position) {
        FortuneReading reading = readings.get(position);
        holder.boundReadingId = reading.getId();
        FortuneTeller teller = dbHelper.getFortuneTeller(reading.getFortuneTellerId());

        holder.tvReadingType.setText(reading.getReadableType());
        holder.tvUserName.setText(reading.getUserName() == null ? "Kullanıcı" : reading.getUserName());
        if (teller != null) {
            holder.tvFortuneTellerName.setText(teller.getName());
            Resources resources = context.getResources();
            int resourceId = resources.getIdentifier(teller.getIconResource(), "drawable", context.getPackageName());
            if (resourceId != 0) holder.ivFortuneTellerIcon.setImageResource(resourceId);
        }

        int iconId = 0;
        String type = reading.getType();
        if ("coffee".equals(type)) iconId = R.drawable.kahvefali;
        else if ("tarot".equals(type)) iconId = R.drawable.tarotfali;
        else if ("palm".equals(type)) iconId = R.drawable.elfali;
        else if ("face".equals(type)) iconId = R.drawable.facehal;
        if (iconId != 0) holder.ivReadingIcon.setImageResource(iconId);

        CountDownTimer previous = countDownTimers.remove(reading.getId());
        if (previous != null) previous.cancel();

        if (reading.isReadyToView()) {
            setStatusText(holder.tvCountdown, "Hazır", R.color.green);
        } else if (FortuneReading.STATUS_FAILED.equals(reading.getStatus())) {
            setStatusText(holder.tvCountdown, "İşlem başarısız", R.color.orange);
        } else if (reading.getRemainingTime() > 0L) {
            startCountdown(holder.tvCountdown, reading);
        } else {
            setStatusText(holder.tvCountdown, "Yorum hazırlanıyor...", R.color.orange);
        }

        holder.cardView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onReadingClicked(reading);
        });
    }

    private void startCountdown(TextView view, FortuneReading reading) {
        long remaining = reading.getRemainingTime();
        if (remaining <= 0L) {
            setStatusText(view, "Yorum hazırlanıyor...", R.color.orange);
            return;
        }
        CountDownTimer timer = new CountDownTimer(remaining, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                long seconds = millisUntilFinished / 1000L;
                long minutes = seconds / 60L;
                seconds %= 60L;
                view.setText(String.format(java.util.Locale.getDefault(), "%d:%02d", minutes, seconds));
                view.setTextColor(context.getResources().getColor(R.color.orange));
            }

            @Override
            public void onFinish() {
                // The estimated wait ending does not mean that the AI result is ready.
                setStatusText(view, "Yorum hazırlanıyor...", R.color.orange);
                countDownTimers.remove(reading.getId());
            }
        };
        countDownTimers.put(reading.getId(), timer);
        timer.start();
    }

    private void setStatusText(TextView view, String text, int colorId) {
        view.setText(text);
        view.setTextColor(context.getResources().getColor(colorId));
    }

    @Override
    public void onViewRecycled(@NonNull ReadingViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder.boundReadingId != -1) {
            CountDownTimer timer = countDownTimers.remove(holder.boundReadingId);
            if (timer != null) timer.cancel();
            holder.boundReadingId = -1;
        }
    }

    @Override
    public int getItemCount() {
        return readings == null ? 0 : readings.size();
    }

    public void updateReadings(List<FortuneReading> newReadings) {
        this.readings = newReadings;
        notifyDataSetChanged();
    }

    public void cancelAllTimers() {
        for (CountDownTimer timer : countDownTimers.values()) timer.cancel();
        countDownTimers.clear();
    }

    public static class ReadingViewHolder extends RecyclerView.ViewHolder {
        CardView cardView;
        ImageView ivReadingIcon;
        ImageView ivFortuneTellerIcon;
        TextView tvReadingType;
        TextView tvFortuneTellerName;
        TextView tvUserName;
        TextView tvCountdown;
        int boundReadingId = -1;

        public ReadingViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = itemView.findViewById(R.id.card_view);
            ivReadingIcon = itemView.findViewById(R.id.iv_reading_icon);
            ivFortuneTellerIcon = itemView.findViewById(R.id.iv_fortune_teller_icon);
            tvReadingType = itemView.findViewById(R.id.tv_reading_type);
            tvFortuneTellerName = itemView.findViewById(R.id.tv_fortune_teller_name);
            tvUserName = itemView.findViewById(R.id.tv_user_name);
            tvCountdown = itemView.findViewById(R.id.tv_countdown);
        }
    }

    public interface ReadingClickListener {
        void onReadingClicked(FortuneReading reading);
    }
}
