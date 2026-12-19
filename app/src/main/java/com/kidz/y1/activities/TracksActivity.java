package com.kidz.y1.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.lifecycle.ViewModelProvider;

import com.kidz.y1.models.Album;
import com.kidz.y1.models.Profile;
import com.kidz.y1.models.Track;
import com.kidz.y1.utils.Constants;
import com.kidz.y1.utils.NavigationHelper;
import com.kidz.y1.viewmodels.TracksViewModel;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class TracksActivity extends CoverFlowActivity {
    private TracksViewModel viewModel;
    private Album album;
    private List<Track> tracks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        File profileDirectory = NavigationHelper.getProfileDirectory(getIntent());
        File albumDirectory = NavigationHelper.getAlbumDirectory(getIntent());
        
        if (profileDirectory != null && albumDirectory != null) {
            Profile profile = new Profile(profileDirectory);
            album = new Album(albumDirectory, profile);
        }
        
        super.onCreate(savedInstanceState);
        
        viewModel = new ViewModelProvider(this).get(TracksViewModel.class);
        
        if (album != null) {
            viewModel.setAlbum(album);
        }
        
        viewModel.getTracks().observe(this, this::onTracksLoaded);
        viewModel.getErrorMessage().observe(this, this::onError);
    }

    @Override
    protected void loadData() {
        if (viewModel == null) {
            items = new ArrayList<>();
            selectedIndex = 0;
            return;
        }
        
        List<Track> currentTracks = viewModel.getTracks().getValue();
        if (currentTracks != null) {
            tracks = currentTracks;
            items = new ArrayList<>();
            for (Track track : tracks) {
                items.add(track.getFile());
            }
        } else {
            items = new ArrayList<>();
        }
    }

    private void onTracksLoaded(List<Track> tracksList) {
        if (tracksList != null) {
            tracks = tracksList;
            items = new ArrayList<>();
            for (Track track : tracks) {
                items.add(track.getFile());
            }
        } else {
            items = new ArrayList<>();
        }
        restoreSelection();
        if (coverFlowView != null && items != null && !items.isEmpty()) {
            coverFlowView.setSelectedIndexWithoutAnimation(selectedIndex);
        }
        updateDisplay();
    }

    private void onError(String error) {
        if (error != null) {
            showErrorMessage(error);
        }
    }

    @Override
    protected ImageType getImageType() {
        return ImageType.TRACK;
    }

    @Override
    protected boolean useNumberedCovers() {
        return true;
    }

    @Override
    protected int getDefaultSelectedIndex() {
        try {
            if (album != null && album.getDirectory() != null && items != null) {
                String last = com.kidz.y1.utils.ResumeStore.getLastTrack(this, album.getDirectory());
                if (last != null) {
                    for (int i = 0; i < items.size(); i++) {
                        if (items.get(i).getAbsolutePath().equals(last)) {
                            return i;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    @Override
    protected String getEmptyMessage() {
        // Diagnostic: show what Kidz actually sees in the folder
        StringBuilder sb = new StringBuilder(getString(com.kidz.y1.R.string.tracks_none));
        try {
            if (album != null && album.getDirectory() != null) {
                File dir = album.getDirectory();
                File[] files = dir.listFiles();
                sb.append("\n").append(dir.getName());
                if (files == null) {
                    sb.append("\n").append(getString(com.kidz.y1.R.string.folder_unreadable));
                } else {
                    sb.append("\n").append(getString(com.kidz.y1.R.string.files_count, files.length));
                    int shown = 0;
                    for (File f : files) {
                        if (shown++ >= 3) { break; }
                        sb.append("\n").append(f.isFile() ? "F " : "D ").append(f.getName());
                    }
                }
            }
        } catch (Exception e) {
            sb.append("\n").append(e);
        }
        return sb.toString();
    }

    @Override
    protected String getItemName(File item) {
        return Constants.stripAudioExtension(item.getName());
    }

    @Override
    protected String getSelectionExtraKey() {
        return Constants.EXTRA_TRACK_SELECTED_INDEX;
    }

    @Override
    protected void handleCenterClick() {
        if (items == null || items.isEmpty() || tracks.isEmpty() || album == null) {
            return;
        }
        selectedIndex = coverFlowView.getSelectedIndex();
        if (selectedIndex >= 0 && selectedIndex < tracks.size()) {
            Track selectedTrack = tracks.get(selectedIndex);
            int profileIndex = getIntent().getIntExtra(Constants.EXTRA_PROFILE_SELECTED_INDEX, -1);
            int albumIndex = getIntent().getIntExtra(Constants.EXTRA_ALBUM_SELECTED_INDEX, -1);
            Intent intent = NavigationHelper.createNowPlayingIntent(
                    this, 
                    selectedTrack.getFile(), 
                    album.getProfile().getDirectory(),
                    album.getDirectory(), 
                    profileIndex, 
                    albumIndex, 
                    selectedIndex
            );
            startActivity(intent);
            finish();
        }
    }

    @Override
    protected void handleBackPress() {
        if (album == null) {
            return;
        }
        int albumIndex = getIntent().getIntExtra(Constants.EXTRA_ALBUM_SELECTED_INDEX, -1);
        int profileIndex = getIntent().getIntExtra(Constants.EXTRA_PROFILE_SELECTED_INDEX, -1);
        Intent intent = NavigationHelper.createAlbumsBackIntent(
                this, 
                album.getProfile().getDirectory(), 
                profileIndex
        );
        intent.putExtra(Constants.EXTRA_ALBUM_SELECTED_INDEX, albumIndex);
        startActivity(intent);
        finish();
    }
}
