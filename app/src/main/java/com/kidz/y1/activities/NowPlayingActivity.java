package com.kidz.y1.activities;

import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.request.RequestOptions;
import android.util.TypedValue;
import com.kidz.y1.R;
import com.kidz.y1.utils.ImageHelper;
import com.kidz.y1.utils.MusicFileScanner;
import com.kidz.y1.utils.NavigationHelper;
import com.kidz.y1.utils.ChapterReader;
import com.kidz.y1.utils.Constants;
import com.kidz.y1.utils.GlideOptionsCache;
import com.kidz.y1.utils.Logger;
import com.kidz.y1.utils.ProgressUpdateObserver;
import com.kidz.y1.utils.ResumeStore;
import com.kidz.y1.utils.VolumeManager;

import java.io.File;
import java.util.List;

public class NowPlayingActivity extends BaseActivity {
    private ImageView coverView;
    private TextView titleText;
    private com.kidz.y1.views.LectureLayout lecture;
    private final android.os.Handler tickHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshLecture();
            tickHandler.postDelayed(this, 250);
        }
    };

    private MediaPlayer mediaPlayer;
    private List<ChapterReader.Chapter> chapters = new java.util.ArrayList<>();
    private boolean longSeekDone = false;
    private boolean resumable = false;
    private final android.os.Handler saveHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable saveRunnable = new Runnable() {
        @Override
        public void run() {
            savePositionNow();
            saveHandler.postDelayed(this, 5000);
        }
    };
    private boolean isPlaying = false;
    private File trackFile;
    private File albumDirectory;
    private int trackIndex = 0;
    private List<File> trackFiles;

    private ProgressUpdateObserver progressUpdateObserver;

    private VolumeManager volumeManager;
    private PowerManager.WakeLock wakeLock;
    private int cornerRadius;
    private int coverSize;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, Constants.WAKE_LOCK_TAG);

        volumeManager = new VolumeManager(this, this::updateVolumeIcon);
        startPlayback();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (progressUpdateObserver != null) {
            getLifecycle().removeObserver(progressUpdateObserver);
            progressUpdateObserver = null;
        }
        releaseMediaPlayer();
        releaseWakeLock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        contentLayout.setFocusable(true);
        contentLayout.requestFocus();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            contentLayout.requestFocus();
        }
    }

    @Override
    protected void setupMainContentArea() {
        getLayoutInflater().inflate(R.layout.activity_now_playing, mainContentLayout);

        float cornerRadiusDp = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                Constants.CORNER_RADIUS_DP,
                getResources().getDisplayMetrics());
        cornerRadius = Math.max(1, (int) cornerRadiusDp);

        trackFile = NavigationHelper.getTrackFile(getIntent());
        albumDirectory = NavigationHelper.getAlbumDirectory(getIntent());
        trackIndex = NavigationHelper.getSelectedIndex(getIntent(), Constants.EXTRA_TRACK_SELECTED_INDEX, 0);

        lecture = findViewById(R.id.lectureLayout);
        coverView = lecture.getCoverView();
        if (mainContentLayout != null) {
            errorMessageText = mainContentLayout.findViewById(R.id.errorMessageText);
        }

        topBarIcon.setVisibility(View.GONE);
        topBarText.setVisibility(View.GONE);

        {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int areaH = dm.heightPixels - (int) (44 * dm.density);
            coverSize = com.kidz.y1.views.LectureLayout.coverSizeFor(dm.widthPixels, areaH);
        }
        coverView.setBackgroundColor(0xFF1E2227);
        coverView.setImageDrawable(null);
        lecture.setTexts(Constants.stripAudioExtension(trackFile != null ? trackFile.getName() : ""),
                albumDirectory != null ? albumDirectory.getName() : "");

        loadTrackInfoAsync();
    }

    @Override
    protected void setupTopBar() {
        super.setupTopBar();
        volumeIcon.setVisibility(View.GONE);
        playPauseIcon.setVisibility(View.GONE);
        topBarIcon.setVisibility(View.GONE);
        topBarText.setVisibility(View.VISIBLE);
        topBarText.setText(getString(com.kidz.y1.R.string.now_playing));
        topBarText.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        topBarText.setPadding((int) (16 * getResources().getDisplayMetrics().density), 0, 0, 0);
    }

    @Override
    protected void setupBottomBar() {
        super.setupBottomBar();
        bottomBar.setVisibility(View.GONE);
    }

    private void loadTrackInfoAsync() {
        trackFiles = MusicFileScanner.scanTracks(albumDirectory);
        if (trackIndex < 0 || trackIndex >= trackFiles.size()) {
            trackIndex = trackFiles.indexOf(trackFile);
            if (trackIndex < 0) {
                trackIndex = 0;
            }
        }

        String imagePath = ImageHelper.findImagePath(trackFile, ImageHelper.ImageType.TRACK);
        if (imagePath == null) {
            imagePath = ImageHelper.findImagePath(albumDirectory, ImageHelper.ImageType.ALBUM);
        }

        loadCoverImage(imagePath);
        updateTrackCounter();
    }

    private void loadCoverImage(String imagePath) {
        RequestOptions baseOptions = GlideOptionsCache.getBaseOptions(
                this, null, coverSize, coverSize);
        
        RequestOptions options = baseOptions
                .transform(new RoundedCorners(cornerRadius));

        if (imagePath != null && !imagePath.startsWith(Constants.ID3_PREFIX)) {
            File imageFile = new File(imagePath);
            if (imageFile.exists()) {
                Glide.with(this)
                        .load(imageFile)
                        .apply(options)
                        .into(coverView);
            } else {
                // Load null to trigger error placeholder (ic_no_cover)
                Glide.with(this)
                        .load((Object) null)
                        .apply(options)
                        .into(coverView);
            }
        } else if (imagePath != null && imagePath.startsWith(Constants.ID3_PREFIX)) {
            Glide.with(this)
                    .load(imagePath)
                    .apply(options)
                    .into(coverView);
        } else {
            // Load null to trigger error placeholder (ic_no_cover)
            Glide.with(this)
                    .load((Object) null)
                    .apply(options)
                    .into(coverView);
        }
    }

    private void updateTrackCounter() {
    }

    /**
     * Starts media playback.
     * Broken down into smaller methods for better maintainability.
     */
    private void startPlayback() {
        contentLayout.requestFocus();

        if (!validateTrackFile()) {
            return;
        }

        try {
            initializeMediaPlayer();
            configureMediaPlayer();
            startMediaPlayback();
        } catch (Exception e) {
            handlePlaybackError(e);
        }
    }

    /**
     * Validates that the track file exists and is accessible.
     * @return true if valid, false otherwise
     */
    private boolean validateTrackFile() {
        if (trackFile == null || !trackFile.exists()) {
            showError(getString(com.kidz.y1.R.string.file_not_found));
            return false;
        }
        return true;
    }

    /**
     * Initializes the MediaPlayer with the track file.
     * @throws Exception if MediaPlayer initialization fails
     */
    private void initializeMediaPlayer() throws Exception {
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setDataSource(trackFile.getAbsolutePath());
        mediaPlayer.prepare();
        chapters = ChapterReader.read(trackFile);
        resumable = ResumeStore.isResumable(trackFile, !chapters.isEmpty(), mediaPlayer.getDuration());
        if (resumable) {
            ResumeStore.saveLastTrack(this, albumDirectory, trackFile);
            int saved = ResumeStore.getPosition(this, trackFile);
            int dur = mediaPlayer.getDuration();
            if (saved > 5000 && saved < dur - 10000) {
                mediaPlayer.seekTo(Math.max(0, saved - 3000));
            }
        }
    }

    /**
     * Configures MediaPlayer callbacks and observers.
     */
    private void configureMediaPlayer() {
        mediaPlayer.setOnCompletionListener(mp -> onPlaybackComplete());
        setupProgressObserver();
    }

    /**
     * Starts media playback and updates UI state.
     */
    private void startMediaPlayback() {
        mediaPlayer.start();
        isPlaying = true;
        saveHandler.removeCallbacks(saveRunnable);
        if (resumable) {
            saveHandler.postDelayed(saveRunnable, 5000);
        }
        acquireWakeLock();
        updatePlayPauseIcon();
    }

    /**
     * Handles playback completion.
     */
    private void onPlaybackComplete() {
        isPlaying = false;
        saveHandler.removeCallbacks(saveRunnable);
        if (resumable && trackFile != null) {
            ResumeStore.clearPosition(this, trackFile);
        }
        resumable = false;
        releaseWakeLock();
        if (progressUpdateObserver != null) {
            getLifecycle().removeObserver(progressUpdateObserver);
            progressUpdateObserver = null;
        }
        updateProgressOnComplete();
        updatePlayPauseIcon();
    }

    /**
     * Updates progress UI when playback completes.
     */
    private void updateProgressOnComplete() {
        refreshLecture();
    }

    /**
     * Handles playback errors.
     * @param e the exception that occurred
     */
    private void handlePlaybackError(Exception e) {
        android.util.Log.e("NowPlayingActivity", "Playback error: " + e.getMessage(), e);
        releaseMediaPlayer();
        showError(getString(com.kidz.y1.R.string.format_unsupported));
    }

    private void showError(String errorMessage) {
        showErrorMessage(errorMessage);
        if (lecture != null) {
            lecture.setVisibility(View.GONE);
        }
        if (titleText != null) {
            titleText.setVisibility(View.GONE);
        }
    }

    private void setupProgressObserver() {
        tickHandler.removeCallbacks(tick);
        if (mediaPlayer != null) {
            tickHandler.post(tick);
        }
    }

    /** Pushes the player state (position, chapter title, volume) into the Lecture screen. */
    private void refreshLecture() {
        if (lecture == null || mediaPlayer == null) {
            return;
        }
        try {
            int pos = mediaPlayer.getCurrentPosition();
            int dur = mediaPlayer.getDuration();
            float frac = dur > 0 ? pos / (float) dur : 0f;
            int cap = com.kidz.y1.utils.KidzSettings.maxVolume(this, android.media.AudioManager.STREAM_MUSIC);
            int vol = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
            lecture.setState(isPlaying, frac, formatTime(pos, dur), formatTime(dur, dur), vol / (float) cap);
            if (!chapters.isEmpty()) {
                int idx = chapterIndexAt(pos);
                String ct = chapters.get(idx).title;
                String name = (ct == null || ct.isEmpty()) ? getString(com.kidz.y1.R.string.chapter_n, idx + 1) : ct;
                lecture.setTexts(name, (idx + 1) + " / " + chapters.size() + "  ·  "
                        + (albumDirectory != null ? albumDirectory.getName() : ""));
            }
        } catch (IllegalStateException ignored) {
        }
    }

    @Deprecated
    private void startProgressUpdates() {
        setupProgressObserver();
    }

    @Deprecated
    private void stopProgressUpdates() {
        if (progressUpdateObserver != null) {
            getLifecycle().removeObserver(progressUpdateObserver);
            progressUpdateObserver = null;
        }
    }

    @Deprecated
    private void updateProgress() {
        refreshLecture();
    }

    private String formatTime(int milliseconds, int totalDuration) {
        int totalSeconds = milliseconds / 1000;
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds % 3600) / 60;
        int seconds = totalSeconds % 60;

        boolean showHours = (totalDuration / 1000) >= 3600;

        if (showHours) {
            return String.format("%d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format("%d:%02d", minutes, seconds);
        }
    }

    private void updatePlayPauseIcon() {
        refreshLecture();
    }

    @Override
    protected void updateVolumeIcon() {
        refreshLecture();
    }

    private void handlePlayPause() {
        if (mediaPlayer == null)
            return;
        com.kidz.y1.utils.Sfx.init(this);
        com.kidz.y1.utils.Sfx.play();
        if (isPlaying) {
            mediaPlayer.pause();
            isPlaying = false;
            releaseWakeLock();
        } else {
            mediaPlayer.start();
            isPlaying = true;
            acquireWakeLock();
            setupProgressObserver();
        }
        updatePlayPauseIcon();
    }

    private void savePositionNow() {
        if (resumable && mediaPlayer != null && trackFile != null) {
            try {
                ResumeStore.savePosition(this, trackFile, mediaPlayer.getCurrentPosition());
            } catch (IllegalStateException ignored) {
            }
        }
    }

    @Override
    protected void onPause() {
        savePositionNow();
        super.onPause();
    }

    private void releaseMediaPlayer() {
        tickHandler.removeCallbacks(tick);
        savePositionNow();
        saveHandler.removeCallbacks(saveRunnable);
        if (progressUpdateObserver != null) {
            getLifecycle().removeObserver(progressUpdateObserver);
            progressUpdateObserver = null;
        }
        releaseWakeLock();
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (IllegalStateException e) {
                Logger.w("NowPlayingActivity", "MediaPlayer in invalid state during stop", e);
            } catch (Exception e) {
                Logger.w("NowPlayingActivity", "Error stopping MediaPlayer", e);
            }
            mediaPlayer.release();
            mediaPlayer = null;
            isPlaying = false;
        }
    }

    private void acquireWakeLock() {
        if (wakeLock != null && !wakeLock.isHeld()) {
            wakeLock.acquire();
        }
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    @Override
    public void onBackPressed() {
        releaseMediaPlayer();

        File profileDir = NavigationHelper.getProfileDirectory(getIntent());
        File albumDir = NavigationHelper.getAlbumDirectory(getIntent());
        int profileIndex = NavigationHelper.getSelectedIndex(getIntent(), Constants.EXTRA_PROFILE_SELECTED_INDEX, -1);
        int albumIndex = NavigationHelper.getSelectedIndex(getIntent(), Constants.EXTRA_ALBUM_SELECTED_INDEX, -1);

        Intent intent;
        if (profileDir != null && com.kidz.y1.utils.MusicFileScanner.scanTracks(albumDir).size() == 1) {
            // Single-track album: the track list was skipped on the way in, skip it on the way back too
            intent = NavigationHelper.createAlbumsBackIntent(this, profileDir, profileIndex);
            intent.putExtra(Constants.EXTRA_ALBUM_SELECTED_INDEX, albumIndex);
        } else {
            intent = NavigationHelper.createTracksBackIntent(this, profileDir, albumDir, profileIndex, albumIndex);
            intent.putExtra(Constants.EXTRA_TRACK_SELECTED_INDEX, trackIndex);
        }
        startActivity(intent);
        finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Long press on next/previous = seek inside the chapter (short press = change chapter)
        if (!chapters.isEmpty() && mediaPlayer != null && event.getRepeatCount() > 0
                && (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS)) {
            longSeekDone = true;
            if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
                seekForward(Constants.SEEK_STEP_SECONDS);
            } else {
                seekBackward(Constants.SEEK_STEP_SECONDS);
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** Index of the chapter containing the given position (ms). */
    private int chapterIndexAt(int posMs) {
        int idx = 0;
        for (int i = 0; i < chapters.size(); i++) {
            if (chapters.get(i).startMs <= posMs) {
                idx = i;
            } else {
                break;
            }
        }
        return idx;
    }

    /**
     * Jumps to the next (dir=1) or previous (dir=-1) chapter.
     * @return false when the file has no chapters or there is no next chapter
     */
    private boolean jumpChapter(int dir) {
        if (chapters.isEmpty() || mediaPlayer == null) {
            return false;
        }
        int pos = mediaPlayer.getCurrentPosition();
        int idx = chapterIndexAt(pos);
        int target;
        if (dir > 0) {
            if (idx + 1 >= chapters.size()) {
                return false;
            }
            target = idx + 1;
        } else {
            // more than 3 s into the chapter: restart it, otherwise go to the previous one
            if (pos - chapters.get(idx).startMs > 3000 || idx == 0) {
                target = idx;
            } else {
                target = idx - 1;
            }
        }
        mediaPlayer.seekTo((int) chapters.get(target).startMs);
        String title = chapters.get(target).title;
        android.widget.Toast.makeText(this,
                (target + 1) + "/" + chapters.size() + (title.isEmpty() ? "" : " - " + title),
                android.widget.Toast.LENGTH_SHORT).show();
        updateProgress();
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (errorMessageText != null && errorMessageText.getVisibility() == View.VISIBLE) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                onBackPressed();
                return true;
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            if (mediaPlayer != null) {
                handlePlayPause();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            volumeManager.adjustVolume(-1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            volumeManager.adjustVolume(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
            com.kidz.y1.utils.Sfx.play();
            if (longSeekDone) {
                longSeekDone = false;
                return true;
            }
            if (mediaPlayer != null) {
                if (!jumpChapter(1)) {
                    seekForward(Constants.SEEK_STEP_SECONDS);
                }
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            com.kidz.y1.utils.Sfx.play();
            if (longSeekDone) {
                longSeekDone = false;
                return true;
            }
            if (mediaPlayer != null) {
                if (!jumpChapter(-1)) {
                    seekBackward(Constants.SEEK_STEP_SECONDS);
                }
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onBackPressed();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    private void seekForward(int seconds) {
        if (mediaPlayer == null)
            return;
        int currentPosition = mediaPlayer.getCurrentPosition();
        int duration = mediaPlayer.getDuration();
        int seekToPosition = Math.min(currentPosition + (seconds * 1000), duration);
        mediaPlayer.seekTo(seekToPosition);
        updateProgress();
    }

    private void seekBackward(int seconds) {
        if (mediaPlayer == null)
            return;
        int currentPosition = mediaPlayer.getCurrentPosition();
        int seekToPosition = Math.max(currentPosition - (seconds * 1000), 0);
        mediaPlayer.seekTo(seekToPosition);
        updateProgress();
    }
}
