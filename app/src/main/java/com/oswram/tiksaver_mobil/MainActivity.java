package com.oswram.tiksaver_mobil;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.app.DownloadManager;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.ViewGroup;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import androidx.annotation.NonNull;

import java.util.Objects;

@SuppressWarnings({"IfCanBeSwitch", "ReassignedVariable", "ForLoopReplaceableByWhile", "StringValueOfMethod"})
public class MainActivity extends AppCompatActivity {
    private static final Pattern HTTP_URL_PATTERN = Pattern.compile("https?://[^\\s\"'<>]+(?<![.,);])", Pattern.CASE_INSENSITIVE);
    private enum VideoQuality {
        HD,
        SD,
        WATERMARK
    }

    private EditText urlInput;
    private ImageView clearButton;
    private androidx.appcompat.widget.SwitchCompat autoPasteSwitch;
    private TextView pasteButton;
    private TextView formatInfoText;
    private TextView downloadButton;
    private TextView downloadVideoButton;
    private TextView downloadAudioButton;
    private TextView previewAudioButton;
    private TextView statusText;
    private ProgressBar analysisProgressBar;

    // Video preview controls
    private FrameLayout videoPreviewContainer;
    private ImageView coverImageView;
    private VideoView previewVideoView;
    private ProgressBar previewProgressBar;
    private View playPreviewOverlay;
    private TextView closePreviewButton;

    // Image selection gallery
    private View imageSelectionContainer;
    private TextView imageSelectionCountText;
    private TextView selectAllImagesButton;
    private ImageSelectionAdapter imageSelectionAdapter;

    // Creator & metadata
    private View authorContainer;
    private ImageView authorAvatarImageView;
    private TextView authorNameText;
    private TextView authorUniqueIdText;
    private TextView durationBadgeText;
    private TextView titleText;
    private TextView createDateText;

    // Engagement stats
    private View statsContainer;
    private TextView statsLikesText;
    private TextView statsCommentsText;
    private TextView statsSharesText;
    private TextView statsViewsText;

    // Mini Audio Player
    private View audioPlayerContainer;
    private TextView audioStatusLabel;
    private TextView audioTimeText;
    private AudioWaveformView audioWaveformView;
    private boolean isAudioPrepared = false;
    private String currentLoadedAudioUrl = "";

    // Quality / size selector
    private View qualitySelectorContainer;
    private RadioButton radioQualityHd;
    private RadioButton radioQualitySd;
    private RadioButton radioQualityWm;
    private VideoQuality selectedVideoQuality = VideoQuality.HD;

    private TikTokDownloadViewModel viewModel;
    private final AndroidVideoDownloader videoDownloader = new AndroidVideoDownloader();
    private final Set<Long> pendingDownloadIds = new HashSet<>();
    private final Map<Long, String> pendingDownloadFolders = new HashMap<>();
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private VideoInfo currentVideoInfo;
    private boolean isLoading;
    private boolean isDownloadInProgress;
    private boolean isCompletedProgressVisible;
    private long activeDownloadId = -1L;
    private String activeDownloadKind = "archivo";
    private boolean activeDownloadIsAudio = false;
    private boolean lastCompletedWasAudio = false;
    private int activeDownloadPercent = -1;
    private boolean lastStatusIsError = false;
    private static boolean hasCheckedUpdatesOnStart = false;
    private boolean isDownloadReceiverRegistered;
    private BroadcastReceiver downloadReceiver;
    private String lastDetectedUrl = "";
    private MediaPlayer audioMediaPlayer;
    private boolean isAudioPreparing = false;
    private final Runnable audioSeekRunnable = this::updateAudioSeekProgress;
    private final Runnable downloadProgressRunnable = this::updateDownloadProgress;
    private final Runnable hideCompletedProgressRunnable = () -> {
        isCompletedProgressVisible = false;
        refreshProgressBarState();
        updateDownloadButtons();
    };

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            lastDetectedUrl = savedInstanceState.getString("last_detected_url", "");
        }
        boolean isDarkTheme = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("dark_mode_enabled", false);
        AppCompatDelegate.setDefaultNightMode(
                isDarkTheme ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        urlInput = findViewById(R.id.urlInput);
        clearButton = findViewById(R.id.clearButton);
        autoPasteSwitch = findViewById(R.id.autoPasteSwitch);
        pasteButton = findViewById(R.id.pasteButton);
        formatInfoText = findViewById(R.id.formatInfoText);
        downloadButton = findViewById(R.id.downloadButton);
        downloadVideoButton = findViewById(R.id.downloadVideoButton);
        downloadAudioButton = findViewById(R.id.downloadAudioButton);
        previewAudioButton = findViewById(R.id.previewAudioButton);
        statusText = findViewById(R.id.statusText);
        analysisProgressBar = findViewById(R.id.analysisProgressBar);

        // Video preview
        videoPreviewContainer = findViewById(R.id.videoPreviewContainer);
        coverImageView = findViewById(R.id.coverImageView);
        previewVideoView = findViewById(R.id.previewVideoView);
        previewProgressBar = findViewById(R.id.previewProgressBar);
        playPreviewOverlay = findViewById(R.id.playPreviewOverlay);
        closePreviewButton = findViewById(R.id.closePreviewButton);

        // Image selection
        imageSelectionContainer = findViewById(R.id.imageSelectionContainer);
        imageSelectionCountText = findViewById(R.id.imageSelectionCountText);
        selectAllImagesButton = findViewById(R.id.selectAllImagesButton);
        RecyclerView imageSelectionRecyclerView = findViewById(R.id.imageSelectionRecyclerView);

        // Metadata
        authorContainer = findViewById(R.id.authorContainer);
        authorAvatarImageView = findViewById(R.id.authorAvatarImageView);
        authorNameText = findViewById(R.id.authorNameText);
        authorUniqueIdText = findViewById(R.id.authorUniqueIdText);
        durationBadgeText = findViewById(R.id.durationBadgeText);
        titleText = findViewById(R.id.titleText);
        titleText.setOnClickListener(v -> {
            if (titleText.getMaxLines() == 2) {
                titleText.setMaxLines(Integer.MAX_VALUE);
            } else {
                titleText.setMaxLines(2);
            }
        });
        createDateText = findViewById(R.id.createDateText);

        // Stats
        statsContainer = findViewById(R.id.statsContainer);
        statsLikesText = findViewById(R.id.statsLikesText);
        statsCommentsText = findViewById(R.id.statsCommentsText);
        statsSharesText = findViewById(R.id.statsSharesText);
        statsViewsText = findViewById(R.id.statsViewsText);

        // Mini Audio Player
        audioPlayerContainer = findViewById(R.id.audioPlayerContainer);
        audioStatusLabel = findViewById(R.id.audioStatusLabel);
        audioTimeText = findViewById(R.id.audioTimeText);
        audioWaveformView = findViewById(R.id.audioWaveformView);

        // Quality selector
        qualitySelectorContainer = findViewById(R.id.qualitySelectorContainer);
        RadioGroup qualityRadioGroup = findViewById(R.id.qualityRadioGroup);
        radioQualityHd = findViewById(R.id.radioQualityHd);
        radioQualitySd = findViewById(R.id.radioQualitySd);
        radioQualityWm = findViewById(R.id.radioQualityWm);

        TextView headerTitle = findViewById(R.id.headerTitleText);
        if (headerTitle != null) {
            headerTitle.setText(getString(R.string.app_name) + " v" + BuildConfig.VERSION_NAME);
        }
        ImageView historyButton = findViewById(R.id.historyButton);
        ImageView settingsButton = findViewById(R.id.settingsButton);
        if (settingsButton != null) {
            settingsButton.setOnClickListener(v -> showSettingsDialog());
        }
        TextView themeToggleButton = findViewById(R.id.themeToggleButton);
        if (themeToggleButton != null) {
            themeToggleButton.setText(isDarkTheme ? R.string.theme_toggle_dark : R.string.theme_toggle_light);
            themeToggleButton.setOnClickListener(v -> {
                boolean currentDark = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                        .getBoolean("dark_mode_enabled", false);
                boolean nextDark = !currentDark;
                getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                        .edit()
                        .putBoolean("dark_mode_enabled", nextDark)
                        .apply();
                applyLiveTheme(nextDark);
                AppCompatDelegate.setDefaultNightMode(
                        nextDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
                );
            });
        }

        downloadButton.setText(R.string.analyze);
        downloadReceiver = createDownloadReceiver();

        imageSelectionAdapter = new ImageSelectionAdapter(this, new ImageSelectionAdapter.OnSelectionChangedListener() {
            @Override
            public void onSelectionChanged(int selectedCount, int totalCount) {
                updateImageSelectionUI(selectedCount, totalCount);
            }

            @Override
            public void onImageZoomRequested(String imageUrl) {
                showFullScreenImageDialog(imageUrl);
            }
        });
        imageSelectionRecyclerView.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        imageSelectionRecyclerView.setAdapter(imageSelectionAdapter);

        coverImageView.setOnLongClickListener(v -> {
            if (currentVideoInfo != null && currentVideoInfo.getThumbnailUrl() != null && !currentVideoInfo.getThumbnailUrl().isEmpty()) {
                showFullScreenImageDialog(currentVideoInfo.getThumbnailUrl());
                return true;
            }
            return false;
        });

        selectAllImagesButton.setOnClickListener(v -> {
            if (imageSelectionAdapter.isAllSelected()) {
                imageSelectionAdapter.deselectAll();
            } else {
                imageSelectionAdapter.selectAll();
            }
        });

        playPreviewOverlay.setOnClickListener(v -> startVideoPreview());
        closePreviewButton.setOnClickListener(v -> stopVideoPreview());

        audioWaveformView.setOnWaveformSeekListener(new AudioWaveformView.OnWaveformSeekListener() {
            @Override
            public void onSeekPreview(int progressPercent) {
                if (isAudioPrepared && audioMediaPlayer != null) {
                    int duration = audioMediaPlayer.getDuration();
                    int newPos = (int) ((progressPercent / 100.0) * duration);
                    updateAudioTimeDisplay(newPos, duration);
                }
            }

            @Override
            public void onSeekCommitted(int progressPercent) {
                if (isAudioPrepared && audioMediaPlayer != null) {
                    int duration = audioMediaPlayer.getDuration();
                    int newPos = (int) ((progressPercent / 100.0) * duration);
                    audioMediaPlayer.seekTo(newPos);
                    updateAudioTimeDisplay(newPos, duration);
                }
            }
        });

        qualityRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radioQualityHd) {
                selectedVideoQuality = VideoQuality.HD;
            } else if (checkedId == R.id.radioQualitySd) {
                selectedVideoQuality = VideoQuality.SD;
            } else if (checkedId == R.id.radioQualityWm) {
                selectedVideoQuality = VideoQuality.WATERMARK;
            }
            updateDownloadButtons();
        });

        viewModel = new ViewModelProvider(this).get(TikTokDownloadViewModel.class);
        observeViewModel();

        urlInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearButton.setVisibility(s.length() > 0 ? ImageView.VISIBLE : ImageView.GONE);
                if (currentVideoInfo == null) {
                    updateFormatPreviewFromUrl(s.toString());
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        clearButton.setOnClickListener(view -> {
            if (isLoading) {
                viewModel.cancelAnalysis();
            }
            stopVideoPreview();
            stopAudioPreview();
            urlInput.setText("");
            setVideoInfo(null);
            setStatus("Listo para descargar.", false);
        });

        pasteButton.setOnClickListener(view -> pasteFromClipboard());
        downloadButton.setOnClickListener(view -> analyzeVideo());
        downloadVideoButton.setOnClickListener(view -> startPrimaryDownload());
        downloadAudioButton.setOnClickListener(view -> startAudioDownload());
        previewAudioButton.setOnClickListener(view -> toggleAudioPreview());
        historyButton.setOnClickListener(view -> {
            Intent intent = new Intent(this, HistoryActivity.class);
            startActivity(intent);
        });

        boolean autoPasteEnabled = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("auto_paste_enabled", true);
        autoPasteSwitch.setChecked(autoPasteEnabled);
        autoPasteSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                    .edit()
                    .putBoolean("auto_paste_enabled", isChecked)
                    .apply();
            if (isChecked) {
                lastDetectedUrl = "";
                checkClipboardForUrl();
            }
        });

        setLoading(false);
        setVideoInfo(null);
        applyLiveTheme(isDarkTheme);

        handleIntent(getIntent());

        if (!hasCheckedUpdatesOnStart) {
            hasCheckedUpdatesOnStart = true;
            checkForAppUpdates(false);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("last_detected_url", lastDetectedUrl);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean isDark = (newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        applyLiveTheme(isDark);
    }

    private void applyLiveTheme(boolean isDark) {
        Configuration config = new Configuration(getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (isDark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        Context themedCtx = createConfigurationContext(config);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(!isDark);
        insetsController.setAppearanceLightNavigationBars(!isDark);

        int appBg = ContextCompat.getColor(themedCtx, R.color.app_background);
        int textPrimary = ContextCompat.getColor(themedCtx, R.color.text_primary);
        int textSecondary = ContextCompat.getColor(themedCtx, R.color.text_secondary);
        int btnSecondaryBg = ContextCompat.getColor(themedCtx, R.color.button_secondary_bg);
        int btnSecondaryText = ContextCompat.getColor(themedCtx, R.color.button_secondary_text);
        int dividerColor = ContextCompat.getColor(themedCtx, R.color.line_divider);
        int brandColor = ContextCompat.getColor(themedCtx, R.color.tik_brand);
        int statusColor = ContextCompat.getColor(themedCtx, lastStatusIsError ? R.color.status_error : R.color.status_normal);

        View mainRoot = findViewById(R.id.main);
        if (mainRoot != null) {
            mainRoot.setBackgroundColor(appBg);
        }

        TextView headerTitle = findViewById(R.id.headerTitleText);
        if (headerTitle != null) {
            headerTitle.setTextColor(textPrimary);
        }

        ImageView historyBtn = findViewById(R.id.historyButton);
        if (historyBtn != null) {
            historyBtn.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            historyBtn.setImageTintList(ColorStateList.valueOf(textPrimary));
        }

        ImageView settingsBtn = findViewById(R.id.settingsButton);
        if (settingsBtn != null) {
            settingsBtn.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            settingsBtn.setImageTintList(ColorStateList.valueOf(textPrimary));
        }

        TextView themeBtn = findViewById(R.id.themeToggleButton);
        if (themeBtn != null) {
            themeBtn.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            themeBtn.setTextColor(btnSecondaryText);
            themeBtn.setText(isDark ? R.string.theme_toggle_dark : R.string.theme_toggle_light);
        }

        View mainCard = findViewById(R.id.mainCardLayout);
        if (mainCard != null) {
            mainCard.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_white_card));
        }

        TextView autoDetectLbl = findViewById(R.id.autoDetectLabel);
        if (autoDetectLbl != null) {
            autoDetectLbl.setTextColor(textSecondary);
        }

        if (autoPasteSwitch != null) {
            autoPasteSwitch.setTrackTintList(ColorStateList.valueOf(dividerColor));
        }

        View inputContainer = findViewById(R.id.urlInputContainer);
        if (inputContainer != null) {
            inputContainer.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_input));
        }

        if (urlInput != null) {
            urlInput.setTextColor(textPrimary);
        }

        if (clearButton != null) {
            clearButton.setImageTintList(ColorStateList.valueOf(textSecondary));
        }

        if (pasteButton != null) {
            pasteButton.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            pasteButton.setTextColor(btnSecondaryText);
        }

        if (formatInfoText != null) {
            formatInfoText.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_input));
            formatInfoText.setTextColor(textSecondary);
        }

        if (statusText != null) {
            statusText.setTextColor(statusColor);
        }

        if (videoPreviewContainer instanceof MaterialCardView) {
            MaterialCardView previewCard = (MaterialCardView) videoPreviewContainer;
            previewCard.setCardBackgroundColor(btnSecondaryBg);
            previewCard.setStrokeColor(ColorStateList.valueOf(dividerColor));
        }

        if (playPreviewOverlay instanceof ViewGroup) {
            playPreviewOverlay.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            ViewGroup overlayGroup = (ViewGroup) playPreviewOverlay;
            if (overlayGroup.getChildCount() > 1 && overlayGroup.getChildAt(1) instanceof TextView) {
                ((TextView) overlayGroup.getChildAt(1)).setTextColor(btnSecondaryText);
            }
        }

        if (imageSelectionCountText != null) {
            imageSelectionCountText.setTextColor(textPrimary);
        }
        if (selectAllImagesButton != null) {
            selectAllImagesButton.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            selectAllImagesButton.setTextColor(btnSecondaryText);
        }

        if (authorNameText != null) {
            authorNameText.setTextColor(textPrimary);
        }
        if (authorUniqueIdText != null) {
            authorUniqueIdText.setTextColor(textSecondary);
        }
        if (durationBadgeText != null) {
            durationBadgeText.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_paste_button));
            durationBadgeText.setTextColor(btnSecondaryText);
        }
        if (titleText != null) {
            titleText.setTextColor(textPrimary);
        }
        if (createDateText != null) {
            createDateText.setTextColor(textSecondary);
        }

        TextView[] statViews = {statsLikesText, statsCommentsText, statsSharesText, statsViewsText};
        for (TextView sv : statViews) {
            if (sv != null) {
                sv.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_stat_pill));
                sv.setTextColor(textPrimary);
            }
        }

        if (audioPlayerContainer != null) {
            audioPlayerContainer.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_stat_pill));
        }
        if (audioStatusLabel != null) {
            audioStatusLabel.setTextColor(textPrimary);
        }
        if (audioTimeText != null) {
            audioTimeText.setTextColor(textSecondary);
        }
        if (audioWaveformView != null) {
            audioWaveformView.updateThemeColors(brandColor, dividerColor);
        }

        TextView qualityTitle = findViewById(R.id.qualitySelectorTitle);
        if (qualityTitle != null) {
            qualityTitle.setTextColor(textPrimary);
        }

        RadioButton[] radios = {radioQualityHd, radioQualitySd, radioQualityWm};
        for (RadioButton rb : radios) {
            if (rb != null) {
                rb.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_quality_pill));
                rb.setTextColor(textPrimary);
            }
        }

        if (downloadAudioButton != null) {
            downloadAudioButton.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_secondary_download_button));
            downloadAudioButton.setTextColor(brandColor);
        }

        ViewGroup featuresGroup = findViewById(R.id.featuresContainer);
        if (featuresGroup != null) {
            int count = featuresGroup.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = featuresGroup.getChildAt(i);
                if (child instanceof ViewGroup) {
                    child.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_white_card));
                    ViewGroup cardGroup = (ViewGroup) child;
                    if (cardGroup.getChildCount() >= 3) {
                        View iconView = cardGroup.getChildAt(0);
                        View titleView = cardGroup.getChildAt(1);
                        View descView = cardGroup.getChildAt(2);
                        iconView.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_feature_icon));
                        if (titleView instanceof TextView) {
                            ((TextView) titleView).setTextColor(textPrimary);
                        }
                        if (descView instanceof TextView) {
                            ((TextView) descView).setTextColor(textSecondary);
                        }
                    }
                }
            }
        }

        View bottomSection = findViewById(R.id.bottomSectionContainer);
        if (bottomSection != null) {
            bottomSection.setBackground(AppCompatResources.getDrawable(themedCtx, R.drawable.bg_page_bottom));
        }
        TextView howTitle = findViewById(R.id.howItWorksTitleText);
        if (howTitle != null) {
            howTitle.setTextColor(textPrimary);
        }
        TextView howDesc = findViewById(R.id.howItWorksDescText);
        if (howDesc != null) {
            howDesc.setTextColor(textSecondary);
        }
        if (imageSelectionAdapter != null && imageSelectionAdapter.getItemCount() > 0) {
            imageSelectionAdapter.notifyItemRangeChanged(0, imageSelectionAdapter.getItemCount());
        }
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (autoPasteSwitch != null && autoPasteSwitch.isChecked() && hasWindowFocus()) {
            checkClipboardForUrl();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && autoPasteSwitch != null && autoPasteSwitch.isChecked()) {
            checkClipboardForUrl();
            progressHandler.postDelayed(() -> {
                if (!isFinishing() && hasWindowFocus() && autoPasteSwitch != null && autoPasteSwitch.isChecked()) {
                    checkClipboardForUrl();
                }
            }, 180L);
        }
    }

    @Override
    protected void onPause() {
        stopVideoPreview();
        stopAudioPreview();
        super.onPause();
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerDownloadReceiver();
    }

    @Override
    protected void onStop() {
        stopVideoPreview();
        stopAudioPreview();
        stopDownloadProgressTracking();
        unregisterDownloadReceiver();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        releaseAudioPlayer();
        super.onDestroy();
    }

    private void pasteFromClipboard() {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData primaryClip = clipboardManager != null ? clipboardManager.getPrimaryClip() : null;

        if (primaryClip == null || primaryClip.getItemCount() == 0) {
            setStatus("El portapapeles no contiene texto.", true);
            return;
        }

        CharSequence clipboardText = primaryClip.getItemAt(0).coerceToText(this);

        if (clipboardText == null || clipboardText.toString().trim().isEmpty()) {
            setStatus("El portapapeles no contiene texto.", true);
            return;
        }

        String text = clipboardText.toString().trim();
        String extractedUrl = extractUrl(text);
        
        if (extractedUrl.isEmpty()) {
            setStatus("No se encontró un enlace válido en el portapapeles.", true);
            return;
        }

        urlInput.setText(extractedUrl);
        urlInput.setSelection(urlInput.getText().length());
        setStatus(buildDetectedLinkStatus(extractedUrl), false);
    }

    private void checkClipboardForUrl() {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) {
            return;
        }

        ClipData primaryClip = clipboardManager.getPrimaryClip();
        if (primaryClip == null || primaryClip.getItemCount() == 0) {
            return;
        }

        CharSequence clipboardText = primaryClip.getItemAt(0).coerceToText(this);
        if (clipboardText == null) {
            return;
        }

        String text = clipboardText.toString().trim();
        String extractedUrl = extractUrl(text);

        if (!extractedUrl.isEmpty() && TikTokUrlValidator.isTikTokUrl(extractedUrl)) {
            if (!Objects.equals(extractedUrl, lastDetectedUrl)) {
                lastDetectedUrl = extractedUrl;
                urlInput.setText(extractedUrl);
                urlInput.setSelection(urlInput.getText().length());
                setStatus(buildDetectedLinkStatus(extractedUrl), false);
                analyzeVideo();
            }
        }
    }

    private void handleIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) {
            return;
        }

        String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (sharedText != null && !sharedText.trim().isEmpty()) {
            String extractedUrl = extractUrl(sharedText);
            if (!extractedUrl.isEmpty() && TikTokUrlValidator.isTikTokUrl(extractedUrl)) {
                urlInput.setText(extractedUrl);
                urlInput.setSelection(urlInput.getText().length());
                setStatus(buildDetectedLinkStatus(extractedUrl), false);
                analyzeVideo();
            }
        }
    }

    private String buildDetectedLinkStatus(String url) {
        TikTokUrlValidator.LinkMediaType type = TikTokUrlValidator.detectLinkMediaType(url);
        if (type == TikTokUrlValidator.LinkMediaType.IMAGE) {
            return "Enlace de imagen/galería detectado. Pulsa Analizar para continuar.";
        }
        if (type == TikTokUrlValidator.LinkMediaType.VIDEO) {
            return "Enlace de video detectado. Pulsa Analizar para continuar.";
        }
        return "Enlace de TikTok detectado. Pulsa Analizar para verificar si es imagen o video.";
    }

    @SuppressLint("SetTextI18n")
    private void updateFormatPreviewFromUrl(String rawUrl) {
        if (formatInfoText == null) {
            return;
        }
        String trimmed = rawUrl == null ? "" : rawUrl.trim();
        if (trimmed.isEmpty()) {
            formatInfoText.setText(R.string.format_default);
            return;
        }

        TikTokUrlValidator.LinkMediaType type = TikTokUrlValidator.detectLinkMediaType(trimmed);
        if (type == TikTokUrlValidator.LinkMediaType.IMAGE) {
            formatInfoText.setText("Enlace detectado: Imagen / Galería (JPG)");
        } else if (type == TikTokUrlValidator.LinkMediaType.VIDEO) {
            formatInfoText.setText("Enlace detectado: Video (MP4 HD + audio)");
        } else if (type == TikTokUrlValidator.LinkMediaType.SHORT_OR_UNKNOWN) {
            formatInfoText.setText("Enlace corto: se verificará tipo al analizar");
        } else {
            formatInfoText.setText("MP4 HD / Imágenes JPG + audio");
        }
    }

    private String extractUrl(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        Matcher matcher = HTTP_URL_PATTERN.matcher(text);
        return matcher.find() ? matcher.group().trim() : "";
    }

    private void analyzeVideo() {
        if (isLoading) {
            viewModel.cancelAnalysis();
            return;
        }
        hideKeyboard();
        viewModel.analyzeVideo(urlInput.getText().toString());
    }

    private void setLoading(boolean isLoading) {
        this.isLoading = isLoading;
        urlInput.setEnabled(!isLoading);
        pasteButton.setEnabled(!isLoading);
        clearButton.setEnabled(true);
        downloadButton.setEnabled(true);
        downloadButton.setText(isLoading ? R.string.cancel : R.string.analyze);
        refreshProgressBarState();
        updateDownloadButtons();
    }

    private void setStatus(String message, boolean isError) {
        lastStatusIsError = isError;
        statusText.setText(message);
        boolean isDark = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("dark_mode_enabled", false);
        Configuration config = new Configuration(getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (isDark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        Context themedCtx = createConfigurationContext(config);
        statusText.setTextColor(ContextCompat.getColor(themedCtx, isError ? R.color.status_error : R.color.status_normal));
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, this::setLoading);
        viewModel.getStatusMessage().observe(this, uiMessage -> {
            if (uiMessage != null) {
                setStatus(uiMessage.getText(), uiMessage.isError());
            }
        });
        viewModel.getVideoInfo().observe(this, this::setVideoInfo);
    }

    @SuppressLint("SetTextI18n")
    private void setVideoInfo(VideoInfo info) {
        currentVideoInfo = info;

        if (info == null) {
            titleText.setText("");
            titleText.setVisibility(View.GONE);
            createDateText.setText("");
            createDateText.setVisibility(View.GONE);
            authorContainer.setVisibility(View.GONE);
            statsContainer.setVisibility(View.GONE);
            audioPlayerContainer.setVisibility(View.GONE);
            qualitySelectorContainer.setVisibility(View.GONE);
            videoPreviewContainer.setVisibility(View.GONE);
            coverImageView.setVisibility(View.VISIBLE);
            coverImageView.setImageDrawable(null);
            playPreviewOverlay.setVisibility(View.GONE);
            stopVideoPreview();
            stopAudioPreview();
            imageSelectionContainer.setVisibility(View.GONE);
            if (imageSelectionAdapter != null) {
                imageSelectionAdapter.setImages(Collections.emptyList());
            }
            downloadVideoButton.setVisibility(View.GONE);
            downloadAudioButton.setVisibility(View.GONE);
            downloadVideoButton.setText(R.string.download_video);
            updateFormatPreviewFromUrl(urlInput != null ? urlInput.getText().toString() : "");
            updateDownloadButtons();
            return;
        }

        titleText.setMaxLines(2);
        titleText.setVisibility(View.VISIBLE);
        titleText.setText(info.getTitle());
        String formattedDate = formatCreateTime(info.getCreateTime());
        createDateText.setText(formattedDate);
        createDateText.setVisibility(formattedDate.isEmpty() ? View.GONE : View.VISIBLE);
        downloadVideoButton.setVisibility(View.VISIBLE);
        downloadAudioButton.setVisibility(View.VISIBLE);

        // Author details
        authorContainer.setVisibility(View.VISIBLE);
        authorNameText.setText(info.getAuthorName() == null || info.getAuthorName().trim().isEmpty()
                ? "Creador no disponible"
                : info.getAuthorName());
        String uniqueId = info.getAuthorUniqueId();
        if (uniqueId != null && !uniqueId.trim().isEmpty()) {
            authorUniqueIdText.setText(getString(R.string.author_handle_format, uniqueId));
            authorUniqueIdText.setVisibility(View.VISIBLE);
        } else {
            authorUniqueIdText.setVisibility(View.GONE);
        }

        String avatarUrl = info.getAuthorAvatarUrl();
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            Glide.with(this).load(avatarUrl).circleCrop().into(authorAvatarImageView);
        } else {
            authorAvatarImageView.setImageResource(R.drawable.bg_logo_mark);
        }

        // Stats
        statsContainer.setVisibility(View.VISIBLE);
        statsLikesText.setText("❤️ " + formatCount(info.getLikesCount()));
        statsCommentsText.setText("💬 " + formatCount(info.getCommentsCount()));
        statsSharesText.setText("🔁 " + formatCount(info.getSharesCount()));
        statsViewsText.setText("▶️ " + formatCount(info.getViewsCount()));

        // Mini Audio Player
        boolean hasAudio = isHttpsUrl(info.getAudioUrl());
        audioPlayerContainer.setVisibility(hasAudio ? View.VISIBLE : View.GONE);
        stopAudioPreview();

        if (info.isSlideshow()) {
            int imageCount = info.getImageUrls().size();
            videoPreviewContainer.setVisibility(View.GONE);
            qualitySelectorContainer.setVisibility(View.GONE);
            stopVideoPreview();

            imageSelectionContainer.setVisibility(View.VISIBLE);
            imageSelectionAdapter.setImages(info.getImageUrls());

            durationBadgeText.setText(imageCount == 1 ? "1 foto" : imageCount + " fotos");

            if (formatInfoText != null) {
                formatInfoText.setText(imageCount == 1
                        ? "Tipo verificado: Imagen (1 foto JPG)"
                        : "Tipo verificado: Galería (" + imageCount + " imágenes JPG)");
            }
        } else {
            imageSelectionContainer.setVisibility(View.GONE);
            videoPreviewContainer.setVisibility(View.VISIBLE);
            qualitySelectorContainer.setVisibility(View.VISIBLE);
            playPreviewOverlay.setVisibility(View.VISIBLE);
            stopVideoPreview();

            durationBadgeText.setText(formatDuration(info.getDurationSeconds()));

            String coverUrl = info.getThumbnailUrl();
            if (coverUrl == null || coverUrl.trim().isEmpty()) {
                coverImageView.setImageDrawable(null);
            } else {
                Glide.with(this).load(coverUrl).into(coverImageView);
            }

            setupQualityRadioButtons(info);

            if (formatInfoText != null) {
                formatInfoText.setText("Tipo verificado: Video (MP4 HD + audio)");
            }
        }

        updateDownloadButtons();
    }

    @SuppressLint("SetTextI18n")
    private void setupQualityRadioButtons(VideoInfo info) {
        boolean hasHd = info.getHdVideoUrl() != null && !info.getHdVideoUrl().isEmpty();
        boolean hasSd = info.getSdVideoUrl() != null && !info.getSdVideoUrl().isEmpty();
        boolean hasWm = info.getWmVideoUrl() != null && !info.getWmVideoUrl().isEmpty();

        radioQualityHd.setVisibility(hasHd ? View.VISIBLE : View.GONE);
        if (hasHd) {
            String sizeStr = formatFileSize(info.getHdSize());
            radioQualityHd.setText("✨ HD" + (sizeStr.isEmpty() ? "" : "\n" + sizeStr));
        }

        radioQualitySd.setVisibility(hasSd ? View.VISIBLE : View.GONE);
        if (hasSd) {
            String sizeStr = formatFileSize(info.getSdSize());
            radioQualitySd.setText("⚡ SD" + (sizeStr.isEmpty() ? "" : "\n" + sizeStr));
        }

        radioQualityWm.setVisibility(hasWm ? View.VISIBLE : View.GONE);
        if (hasWm) {
            String sizeStr = formatFileSize(info.getWmSize());
            radioQualityWm.setText("🏷️ Marca" + (sizeStr.isEmpty() ? "" : "\n" + sizeStr));
        }

        if (hasHd) {
            radioQualityHd.setChecked(true);
            selectedVideoQuality = VideoQuality.HD;
        } else if (hasSd) {
            radioQualitySd.setChecked(true);
            selectedVideoQuality = VideoQuality.SD;
        } else if (hasWm) {
            radioQualityWm.setChecked(true);
            selectedVideoQuality = VideoQuality.WATERMARK;
        }
    }

    @SuppressLint("SetTextI18n")
    private void showFullScreenImageDialog(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            return;
        }
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xE6000000);

        ImageView fullImageView = new ImageView(this);
        fullImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams imgParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        root.addView(fullImageView, imgParams);

        TextView closeBtn = new TextView(this);
        closeBtn.setText(R.string.close_preview);
        closeBtn.setTextColor(0xFFFFFFFF);
        closeBtn.setTextSize(14f);
        closeBtn.setBackgroundResource(R.drawable.bg_dark_button);
        int padH = (int) (16 * getResources().getDisplayMetrics().density);
        int padV = (int) (8 * getResources().getDisplayMetrics().density);
        closeBtn.setPadding(padH, padV, padH, padV);
        FrameLayout.LayoutParams btnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END
        );
        int margin = (int) (20 * getResources().getDisplayMetrics().density);
        btnParams.setMargins(margin, margin * 2, margin, margin);
        root.addView(closeBtn, btnParams);

        Glide.with(this).load(imageUrl).into(fullImageView);

        closeBtn.setOnClickListener(v -> dialog.dismiss());
        fullImageView.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(root);
        dialog.show();
    }

    private String getSelectedVideoUrl() {
        if (currentVideoInfo == null) {
            return "";
        }
        if (selectedVideoQuality == VideoQuality.HD && currentVideoInfo.getHdVideoUrl() != null && !currentVideoInfo.getHdVideoUrl().isEmpty()) {
            return currentVideoInfo.getHdVideoUrl();
        }
        if (selectedVideoQuality == VideoQuality.SD && currentVideoInfo.getSdVideoUrl() != null && !currentVideoInfo.getSdVideoUrl().isEmpty()) {
            return currentVideoInfo.getSdVideoUrl();
        }
        if (selectedVideoQuality == VideoQuality.WATERMARK && currentVideoInfo.getWmVideoUrl() != null && !currentVideoInfo.getWmVideoUrl().isEmpty()) {
            return currentVideoInfo.getWmVideoUrl();
        }
        return currentVideoInfo.getVideoUrl();
    }

    private String getSelectedVideoSizeLabel() {
        if (currentVideoInfo == null) {
            return "";
        }
        if (selectedVideoQuality == VideoQuality.HD && currentVideoInfo.getHdSize() != null) {
            return formatFileSize(currentVideoInfo.getHdSize());
        }
        if (selectedVideoQuality == VideoQuality.SD && currentVideoInfo.getSdSize() != null) {
            return formatFileSize(currentVideoInfo.getSdSize());
        }
        if (selectedVideoQuality == VideoQuality.WATERMARK && currentVideoInfo.getWmSize() != null) {
            return formatFileSize(currentVideoInfo.getWmSize());
        }
        return "";
    }

    private String getQualityLabel() {
        if (selectedVideoQuality == VideoQuality.HD) {
            return "HD";
        }
        if (selectedVideoQuality == VideoQuality.WATERMARK) {
            return "Con marca";
        }
        return "Estándar";
    }

    private void startVideoPreview() {
        if (currentVideoInfo == null || currentVideoInfo.isSlideshow()) {
            return;
        }

        String previewUrl = currentVideoInfo.getSdVideoUrl() != null && !currentVideoInfo.getSdVideoUrl().isEmpty()
                ? currentVideoInfo.getSdVideoUrl()
                : currentVideoInfo.getVideoUrl();

        if (previewUrl == null || previewUrl.isEmpty()) {
            setStatus("No se encontró una URL válida para la vista previa.", true);
            return;
        }

        stopAudioPreview();
        playPreviewOverlay.setVisibility(View.GONE);
        previewProgressBar.setVisibility(View.VISIBLE);

        previewVideoView.setVisibility(View.VISIBLE);
        previewVideoView.setVideoURI(Uri.parse(previewUrl));
        previewVideoView.setOnPreparedListener(mp -> {
            previewProgressBar.setVisibility(View.GONE);
            coverImageView.setVisibility(View.GONE);
            closePreviewButton.setVisibility(View.VISIBLE);
            mp.setLooping(true);
            previewVideoView.start();
        });
        previewVideoView.setOnErrorListener((mp, what, extra) -> {
            previewProgressBar.setVisibility(View.GONE);
            stopVideoPreview();
            setStatus("No se pudo reproducir la vista previa.", true);
            return true;
        });
    }

    private void stopVideoPreview() {
        if (previewVideoView != null) {
            if (previewVideoView.isPlaying()) {
                previewVideoView.stopPlayback();
            }
            previewVideoView.setVisibility(View.GONE);
        }
        if (previewProgressBar != null) {
            previewProgressBar.setVisibility(View.GONE);
        }
        if (closePreviewButton != null) {
            closePreviewButton.setVisibility(View.GONE);
        }
        if (coverImageView != null && currentVideoInfo != null && !currentVideoInfo.isSlideshow()) {
            coverImageView.setVisibility(View.VISIBLE);
        }
        if (playPreviewOverlay != null && currentVideoInfo != null && !currentVideoInfo.isSlideshow()) {
            playPreviewOverlay.setVisibility(View.VISIBLE);
        }
    }

    private void toggleAudioPreview() {
        if (currentVideoInfo == null || !isHttpsUrl(currentVideoInfo.getAudioUrl())) {
            setStatus("No se encontró audio disponible para este enlace.", true);
            return;
        }

        if (isAudioPreparing) {
            stopAudioPreview();
            return;
        }

        String targetUrl = currentVideoInfo.getAudioUrl();

        if (isAudioPrepared && audioMediaPlayer != null && Objects.equals(currentLoadedAudioUrl, targetUrl)) {
            if (audioMediaPlayer.isPlaying()) {
                audioMediaPlayer.pause();
                progressHandler.removeCallbacks(audioSeekRunnable);
                if (previewAudioButton != null) {
                    previewAudioButton.setText(R.string.play_symbol);
                }
                if (audioWaveformView != null) {
                    audioWaveformView.setPlaying(false);
                }
                if (audioStatusLabel != null) {
                    audioStatusLabel.setText(R.string.audio_player_title);
                }
            } else {
                stopVideoPreview();
                audioMediaPlayer.start();
                if (previewAudioButton != null) {
                    previewAudioButton.setText(R.string.pause_symbol);
                }
                if (audioWaveformView != null) {
                    audioWaveformView.setPlaying(true);
                }
                if (audioStatusLabel != null) {
                    audioStatusLabel.setText(R.string.audio_player_title);
                }
                progressHandler.post(audioSeekRunnable);
            }
            return;
        }

        startAudioPreview(targetUrl);
    }

    private void startAudioPreview(String audioUrl) {
        stopVideoPreview();
        stopAudioPreview();

        isAudioPreparing = true;
        currentLoadedAudioUrl = audioUrl;
        if (previewAudioButton != null) {
            previewAudioButton.setText(R.string.pause_symbol);
        }
        if (audioStatusLabel != null) {
            audioStatusLabel.setText(R.string.preview_audio_loading);
        }

        try {
            if (audioMediaPlayer == null) {
                audioMediaPlayer = new MediaPlayer();
            } else {
                audioMediaPlayer.reset();
            }
            audioMediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            audioMediaPlayer.setDataSource(audioUrl);
            audioMediaPlayer.setOnPreparedListener(mp -> {
                isAudioPreparing = false;
                isAudioPrepared = true;
                if (previewAudioButton != null) {
                    previewAudioButton.setText(R.string.pause_symbol);
                }
                if (audioWaveformView != null) {
                    audioWaveformView.setPlaying(true);
                }
                if (audioStatusLabel != null) {
                    audioStatusLabel.setText(R.string.audio_player_title);
                }
                updateAudioTimeDisplay(0, mp.getDuration());
                mp.start();
                progressHandler.post(audioSeekRunnable);
            });
            audioMediaPlayer.setOnCompletionListener(mp -> {
                progressHandler.removeCallbacks(audioSeekRunnable);
                if (previewAudioButton != null) {
                    previewAudioButton.setText(R.string.play_symbol);
                }
                if (audioWaveformView != null) {
                    audioWaveformView.setPlaying(false);
                    audioWaveformView.setProgress(0);
                }
                if (isAudioPrepared) {
                    mp.seekTo(0);
                    updateAudioTimeDisplay(0, mp.getDuration());
                }
            });
            audioMediaPlayer.setOnErrorListener((mp, what, extra) -> {
                isAudioPreparing = false;
                stopAudioPreview();
                setStatus("No se pudo reproducir el audio de vista previa.", true);
                return true;
            });
            audioMediaPlayer.prepareAsync();
        } catch (Exception e) {
            isAudioPreparing = false;
            stopAudioPreview();
            setStatus("Error al cargar el audio: " + e.getMessage(), true);
        }
    }

    private void updateAudioSeekProgress() {
        if (audioMediaPlayer != null && isAudioPrepared && audioMediaPlayer.isPlaying()) {
            if (audioWaveformView == null || !audioWaveformView.isUserSeeking()) {
                int current = audioMediaPlayer.getCurrentPosition();
                int duration = audioMediaPlayer.getDuration();
                if (duration > 0 && audioWaveformView != null) {
                    int progress = (int) ((current * 100L) / duration);
                    audioWaveformView.setProgress(progress);
                }
                updateAudioTimeDisplay(current, duration);
            }
            progressHandler.postDelayed(audioSeekRunnable, 200L);
        }
    }

    @SuppressLint("SetTextI18n")
    private void updateAudioTimeDisplay(int currentMs, int durationMs) {
        if (audioTimeText == null) {
            return;
        }
        String currentStr = formatDuration(Math.max(0, currentMs / 1000));
        String totalStr = formatDuration(Math.max(0, durationMs / 1000));
        audioTimeText.setText(currentStr + " / " + totalStr);
    }

    private void stopAudioPreview() {
        isAudioPreparing = false;
        isAudioPrepared = false;
        currentLoadedAudioUrl = "";
        progressHandler.removeCallbacks(audioSeekRunnable);
        if (audioMediaPlayer != null) {
            try {
                if (audioMediaPlayer.isPlaying()) {
                    audioMediaPlayer.stop();
                }
            } catch (IllegalStateException ignored) {
            }
            audioMediaPlayer.reset();
        }
        if (previewAudioButton != null) {
            previewAudioButton.setText(R.string.play_symbol);
        }
        if (audioStatusLabel != null) {
            audioStatusLabel.setText(R.string.audio_player_title);
        }
        if (audioWaveformView != null) {
            audioWaveformView.setPlaying(false);
            audioWaveformView.setProgress(0);
        }
        if (audioTimeText != null) {
            audioTimeText.setText(R.string.audio_time_default);
        }
    }

    private void releaseAudioPlayer() {
        stopAudioPreview();
        if (audioMediaPlayer != null) {
            try {
                audioMediaPlayer.release();
            } catch (Exception ignored) {
            }
            audioMediaPlayer = null;
        }
    }

    private String formatCount(Long count) {
        if (count == null || count < 0) {
            return "0";
        }
        if (count < 1000) {
            return "" + count;
        }
        if (count < 1_000_000) {
            return String.format(Locale.US, "%.1fK", count / 1000.0d);
        }
        return String.format(Locale.US, "%.1fM", count / 1_000_000.0d);
    }

    private String formatCreateTime(Long timestampSeconds) {
        if (timestampSeconds == null || timestampSeconds <= 0) {
            return "";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("d 'de' MMMM, yyyy", new Locale("es", "ES"));
        return "Publicado el " + sdf.format(new Date(timestampSeconds * 1000L));
    }

    private String formatFileSize(Long bytes) {
        if (bytes == null || bytes <= 0) {
            return "";
        }
        double mb = bytes / (1024.0d * 1024.0d);
        return String.format(Locale.US, "%.1f MB", mb);
    }

    @SuppressLint("SetTextI18n")
    private void updateImageSelectionUI(int selectedCount, int totalCount) {
        if (imageSelectionCountText != null) {
            imageSelectionCountText.setText(getString(R.string.selected_images_count, selectedCount, totalCount));
        }
        if (selectAllImagesButton != null) {
            selectAllImagesButton.setText(imageSelectionAdapter != null && imageSelectionAdapter.isAllSelected()
                    ? R.string.deselect_all
                    : R.string.select_all);
        }

        if (currentVideoInfo != null && currentVideoInfo.isSlideshow()) {
            boolean allowDownloads = !isLoading && !isDownloadInProgress;
            if (selectedCount == 0) {
                downloadVideoButton.setEnabled(false);
                downloadVideoButton.setAlpha(0.65f);
                downloadVideoButton.setText("Elige 1+ foto");
            } else {
                downloadVideoButton.setEnabled(allowDownloads);
                downloadVideoButton.setAlpha(allowDownloads ? 1f : 0.65f);
                if (selectedCount == totalCount) {
                    downloadVideoButton.setText(totalCount == 1
                            ? "1 Foto • JPG"
                            : "Todas (" + totalCount + " fotos)");
                } else {
                    downloadVideoButton.setText("Guardar (" + selectedCount + " fotos)");
                }
            }
        }
    }

    private String formatDuration(Integer durationSeconds) {
        if (durationSeconds == null || durationSeconds < 0) {
            return "00:00";
        }
        int minutes = durationSeconds / 60;
        int seconds = durationSeconds % 60;
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    @SuppressLint("SetTextI18n")
    private void updateDownloadButtons() {
        boolean allowDownloads = !isLoading && !isDownloadInProgress;

        if (currentVideoInfo != null && currentVideoInfo.isSlideshow()) {
            int selectedCount = imageSelectionAdapter != null ? imageSelectionAdapter.getSelectedCount() : 0;
            int totalCount = currentVideoInfo.getImageUrls().size();
            updateImageSelectionUI(selectedCount, totalCount);
        } else {
            if (isDownloadInProgress && !activeDownloadIsAudio) {
                String pctStr = activeDownloadPercent >= 0 ? " " + activeDownloadPercent + "%" : "...";
                downloadVideoButton.setText("Descargando" + pctStr);
            } else if (isCompletedProgressVisible && !lastCompletedWasAudio) {
                downloadVideoButton.setText("✓ ¡Video listo!");
            } else {
                String qualityLabel = getQualityLabel();
                String selectedSize = getSelectedVideoSizeLabel();
                String prefix = "Con marca".equals(qualityLabel) ? "Con Marca" : "Video " + qualityLabel;
                String buttonLabel = prefix + (selectedSize.isEmpty() ? "" : " • " + selectedSize);
                downloadVideoButton.setText(buttonLabel);
            }

            boolean hasVideoUrl = currentVideoInfo != null && !getSelectedVideoUrl().isEmpty();
            downloadVideoButton.setEnabled(allowDownloads && hasVideoUrl);
            downloadVideoButton.setAlpha(downloadVideoButton.isEnabled() ? 1f : 0.65f);
        }

        if (isDownloadInProgress && activeDownloadIsAudio) {
            String pctStr = activeDownloadPercent >= 0 ? " " + activeDownloadPercent + "%" : "...";
            downloadAudioButton.setText("MP3" + pctStr);
        } else if (isCompletedProgressVisible && lastCompletedWasAudio) {
            downloadAudioButton.setText("✓ ¡MP3 listo!");
        } else {
            downloadAudioButton.setText(R.string.download_audio);
        }

        boolean hasAudioUrl = currentVideoInfo != null && isHttpsUrl(currentVideoInfo.getAudioUrl());
        downloadAudioButton.setEnabled(allowDownloads && hasAudioUrl);
        downloadAudioButton.setAlpha(downloadAudioButton.isEnabled() ? 1f : 0.65f);

        previewAudioButton.setEnabled(allowDownloads && hasAudioUrl);
        previewAudioButton.setAlpha(previewAudioButton.isEnabled() ? 1f : 0.65f);
        if (!hasAudioUrl || !allowDownloads) {
            stopAudioPreview();
        }
    }

    private void startPrimaryDownload() {
        if (currentVideoInfo != null && currentVideoInfo.isSlideshow()) {
            List<String> selectedUrls = imageSelectionAdapter != null ? imageSelectionAdapter.getSelectedUrls() : Collections.emptyList();
            List<Integer> selectedIndices = imageSelectionAdapter != null ? imageSelectionAdapter.getSelectedIndices() : Collections.emptyList();
            if (selectedUrls.isEmpty()) {
                setStatus("Selecciona al menos una imagen para descargar.", true);
                return;
            }
            String countLabel = selectedUrls.size() == 1
                    ? "la imagen seleccionada"
                    : "las " + selectedUrls.size() + " imágenes seleccionadas";
            requestDownloadWithConfirmation(countLabel, () -> downloadSelectedImages(selectedUrls, selectedIndices));
            return;
        }

        if (currentVideoInfo == null) {
            setStatus("Primero analiza un enlace de TikTok.", true);
            return;
        }
        String targetUrl = getSelectedVideoUrl();
        if (targetUrl == null || targetUrl.isEmpty()) {
            setStatus("No se encontró la URL para la calidad seleccionada.", true);
            return;
        }
        String sizeLabel = getSelectedVideoSizeLabel();
        String videoDesc = "el video en calidad " + getQualityLabel()
                + (sizeLabel.isEmpty() ? "" : " (" + sizeLabel + ")");
        requestDownloadWithConfirmation(videoDesc, this::startVideoDownload);
    }

    @SuppressLint("SetTextI18n")
    private void requestDownloadWithConfirmation(String itemDescription, Runnable onConfirmed) {
        boolean confirmBeforeDownload = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("confirm_before_download", true);
        if (!confirmBeforeDownload) {
            onConfirmed.run();
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (22 * density);
        int padTop = (int) (12 * density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padTop, padH, 0);

        TextView messageView = new TextView(this);
        messageView.setText("¿Deseas descargar " + itemDescription + "?");
        messageView.setTextSize(15f);
        container.addView(messageView);

        CheckBox dontAskAgainCheck = new CheckBox(this);
        dontAskAgainCheck.setText("No volver a preguntar al descargar");
        dontAskAgainCheck.setTextSize(13.5f);
        dontAskAgainCheck.setButtonTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.tik_brand)));
        LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        checkParams.topMargin = (int) (12 * density);
        container.addView(dontAskAgainCheck, checkParams);

        new AlertDialog.Builder(this)
                .setTitle("Confirmar descarga")
                .setView(container)
                .setPositiveButton("Sí, descargar", (dialog, which) -> {
                    if (dontAskAgainCheck.isChecked()) {
                        getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                                .edit()
                                .putBoolean("confirm_before_download", false)
                                .apply();
                    }
                    onConfirmed.run();
                })
                .setNegativeButton("No", null)
                .show();
    }

    @SuppressLint("SetTextI18n")
    private void showSettingsDialog() {
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (22 * density);
        int padV = (int) (14 * density);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padH, padV, padH, padV / 2);

        boolean confirmEnabled = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("confirm_before_download", true);
        boolean autoPasteEnabled = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("auto_paste_enabled", true);
        boolean darkEnabled = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("dark_mode_enabled", false);

        int brandColor = ContextCompat.getColor(this, R.color.tik_brand);

        CheckBox confirmCheck = new CheckBox(this);
        confirmCheck.setText("Preguntar antes de descargar (Sí / No)");
        confirmCheck.setTextSize(14.5f);
        confirmCheck.setChecked(confirmEnabled);
        confirmCheck.setButtonTintList(ColorStateList.valueOf(brandColor));
        confirmCheck.setOnCheckedChangeListener((btn, isChecked) ->
                getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                        .edit()
                        .putBoolean("confirm_before_download", isChecked)
                        .apply()
        );
        container.addView(confirmCheck);

        CheckBox autoDetectCheck = new CheckBox(this);
        autoDetectCheck.setText("Auto-detectar enlaces del portapapeles");
        autoDetectCheck.setTextSize(14.5f);
        autoDetectCheck.setChecked(autoPasteEnabled);
        autoDetectCheck.setButtonTintList(ColorStateList.valueOf(brandColor));
        LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        itemParams.topMargin = (int) (10 * density);
        autoDetectCheck.setOnCheckedChangeListener((btn, isChecked) -> {
            if (autoPasteSwitch != null && autoPasteSwitch.isChecked() != isChecked) {
                autoPasteSwitch.setChecked(isChecked);
            }
        });
        container.addView(autoDetectCheck, itemParams);

        CheckBox darkModeCheck = new CheckBox(this);
        darkModeCheck.setText("Modo oscuro");
        darkModeCheck.setTextSize(14.5f);
        darkModeCheck.setChecked(darkEnabled);
        darkModeCheck.setButtonTintList(ColorStateList.valueOf(brandColor));
        LinearLayout.LayoutParams darkParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        darkParams.topMargin = (int) (10 * density);
        darkModeCheck.setOnCheckedChangeListener((btn, isChecked) -> {
            getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                    .edit()
                    .putBoolean("dark_mode_enabled", isChecked)
                    .apply();
            applyLiveTheme(isChecked);
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
            );
        });
        container.addView(darkModeCheck, darkParams);

        TextView versionCardTitle = new TextView(this);
        versionCardTitle.setText("📱 Versión instalada: v" + BuildConfig.VERSION_NAME
                + " (Compilación #" + BuildConfig.VERSION_CODE + ")");
        versionCardTitle.setTextSize(13.5f);
        versionCardTitle.setTypeface(versionCardTitle.getTypeface(), android.graphics.Typeface.BOLD);
        versionCardTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary));

        TextView githubRemoteLabel = new TextView(this);
        githubRemoteLabel.setText("☁️ GitHub Releases: consultando última versión...");
        githubRemoteLabel.setTextSize(12.5f);
        githubRemoteLabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        LinearLayout.LayoutParams ghLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        ghLabelParams.topMargin = (int) (4 * density);

        LinearLayout versionBox = new LinearLayout(this);
        versionBox.setOrientation(LinearLayout.VERTICAL);
        versionBox.setBackgroundResource(R.drawable.bg_stat_pill);
        int boxPadH = (int) (14 * density);
        int boxPadV = (int) (10 * density);
        versionBox.setPadding(boxPadH, boxPadV, boxPadH, boxPadV);
        versionBox.addView(versionCardTitle);
        versionBox.addView(githubRemoteLabel, ghLabelParams);

        LinearLayout.LayoutParams verBoxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        verBoxParams.topMargin = (int) (14 * density);
        container.addView(versionBox, verBoxParams);

        TextView checkUpdatesBtn = new TextView(this);
        checkUpdatesBtn.setText("🔄 Buscar actualizaciones en GitHub");
        checkUpdatesBtn.setTextSize(13.5f);
        checkUpdatesBtn.setTextColor(brandColor);
        checkUpdatesBtn.setGravity(Gravity.CENTER);
        checkUpdatesBtn.setBackgroundResource(R.drawable.bg_secondary_download_button);
        int btnHeight = (int) (44 * density);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                btnHeight
        );
        btnParams.topMargin = (int) (10 * density);
        container.addView(checkUpdatesBtn, btnParams);

        AlertDialog settingsDialog = new AlertDialog.Builder(this)
                .setTitle("⚙️ Opciones  •  v" + BuildConfig.VERSION_NAME)
                .setView(container)
                .setPositiveButton("Listo", null)
                .create();

        GitHubUpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME, new GitHubUpdateChecker.UpdateCheckCallback() {
            @Override
            public void onResult(GitHubUpdateChecker.ReleaseInfo releaseInfo) {
                if (isFinishing() || isDestroyed() || !settingsDialog.isShowing()) {
                    return;
                }
                String remoteTag = releaseInfo.getTagName().isEmpty()
                        ? "v" + BuildConfig.VERSION_NAME
                        : releaseInfo.getTagName();
                if (releaseInfo.isNewer()) {
                    githubRemoteLabel.setText("🚀 En GitHub: " + remoteTag + " (¡Nueva versión disponible!)");
                    githubRemoteLabel.setTextColor(brandColor);
                    checkUpdatesBtn.setText("⬇ Actualizar a " + remoteTag);
                } else {
                    githubRemoteLabel.setText("✅ En GitHub: " + remoteTag + " (Ya tienes la última versión)");
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed() || !settingsDialog.isShowing()) {
                    return;
                }
                githubRemoteLabel.setText("⚠️ GitHub: " + message);
            }
        });

        checkUpdatesBtn.setOnClickListener(v -> {
            settingsDialog.dismiss();
            Toast.makeText(this, "Buscando actualizaciones en GitHub...", Toast.LENGTH_SHORT).show();
            checkForAppUpdates(true);
        });

        settingsDialog.show();
    }

    private void checkForAppUpdates(boolean manualCheck) {
        GitHubUpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME, new GitHubUpdateChecker.UpdateCheckCallback() {
            @Override
            public void onResult(GitHubUpdateChecker.ReleaseInfo releaseInfo) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (releaseInfo.isNewer()) {
                    showUpdateAvailableDialog(releaseInfo);
                } else if (manualCheck) {
                    String latestTag = releaseInfo.getTagName().isEmpty()
                            ? "v" + BuildConfig.VERSION_NAME
                            : releaseInfo.getTagName();
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("✅ App actualizada")
                            .setMessage("Ya tienes la última versión instalada (v" + BuildConfig.VERSION_NAME
                                    + ").\nÚltima versión en GitHub: " + latestTag)
                            .setPositiveButton("Aceptar", null)
                            .setNeutralButton("Ver en GitHub", (d, w) -> openUrlInBrowser(releaseInfo.getHtmlUrl()))
                            .show();
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed() || !manualCheck) {
                    return;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Buscar actualizaciones")
                        .setMessage(message + "\n\n¿Deseas abrir la página de versiones en GitHub directamente?")
                        .setPositiveButton("Abrir GitHub", (d, w) -> openUrlInBrowser(GitHubUpdateChecker.RELEASES_WEB_URL))
                        .setNegativeButton("Cerrar", null)
                        .show();
            }
        });
    }

    private void showUpdateAvailableDialog(GitHubUpdateChecker.ReleaseInfo releaseInfo) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("🚀 ¡Nueva versión disponible!")
                .setMessage(buildUpdateDialogMessage(releaseInfo))
                .setNegativeButton("Más tarde", null);

        if (!releaseInfo.getApkDownloadUrl().isEmpty()) {
            builder.setPositiveButton("⬇ Descargar APK", (d, w) -> downloadUpdateApk(releaseInfo));
            builder.setNeutralButton("Ver en GitHub", (d, w) -> openUrlInBrowser(releaseInfo.getHtmlUrl()));
        } else {
            builder.setPositiveButton("🌐 Ir a GitHub Releases", (d, w) -> openUrlInBrowser(releaseInfo.getHtmlUrl()));
        }

        builder.show();
    }

    private String buildUpdateDialogMessage(GitHubUpdateChecker.ReleaseInfo releaseInfo) {
        StringBuilder msg = new StringBuilder();
        msg.append("Se encontró una nueva versión disponible: ")
                .append(releaseInfo.getTagName())
                .append(" (instalada: v")
                .append(BuildConfig.VERSION_NAME)
                .append(").");

        if (!releaseInfo.getTitle().isEmpty() && !releaseInfo.getTitle().equalsIgnoreCase(releaseInfo.getTagName())) {
            msg.append("\n\n").append(releaseInfo.getTitle());
        }
        if (!releaseInfo.getNotes().isEmpty()) {
            String notes = releaseInfo.getNotes();
            if (notes.length() > 350) {
                notes = notes.substring(0, 350) + "...";
            }
            msg.append("\n\nNovedades:\n").append(notes);
        }
        return msg.toString();
    }

    private void downloadUpdateApk(GitHubUpdateChecker.ReleaseInfo releaseInfo) {
        Toast.makeText(this, "Preparando descarga de " + releaseInfo.getTagName() + "...", Toast.LENGTH_SHORT).show();
        GitHubUpdateChecker.resolveApkDownloadUrl(releaseInfo, directDownloadUrl -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (directDownloadUrl == null || directDownloadUrl.isEmpty()) {
                openUrlInBrowser(releaseInfo.getHtmlUrl());
                return;
            }
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm == null) {
                    openUrlInBrowser(releaseInfo.getHtmlUrl());
                    return;
                }
                String fileName = "TikSaver_" + releaseInfo.getTagName().replaceAll("[^a-zA-Z0-9._-]", "_") + ".apk";
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(directDownloadUrl))
                        .setTitle("Actualización TikSaver " + releaseInfo.getTagName())
                        .setDescription("Descargando nueva versión desde GitHub Releases")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        .setMimeType("application/vnd.android.package-archive")
                        .setAllowedOverMetered(true);
                long id = dm.enqueue(request);
                pendingDownloadIds.add(id);
                pendingDownloadFolders.put(id, "Descargas");
                Toast.makeText(this, "Descargando actualización " + releaseInfo.getTagName() + " en Descargas...", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                openUrlInBrowser(releaseInfo.getHtmlUrl());
            }
        });
    }

    private void openUrlInBrowser(String url) {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir el navegador.", Toast.LENGTH_SHORT).show();
        }
    }

    private void startVideoDownload() {
        if (currentVideoInfo == null) {
            setStatus("Primero analiza un enlace de TikTok.", true);
            return;
        }

        String targetUrl = getSelectedVideoUrl();
        if (targetUrl == null || targetUrl.isEmpty()) {
            setStatus("No se encontró la URL para la calidad seleccionada.", true);
            return;
        }

        String qualityLabel = getQualityLabel();
        try {
            long downloadId = videoDownloader.downloadVideo(this, targetUrl, currentVideoInfo.getTitle());
            pendingDownloadIds.add(downloadId);
            pendingDownloadFolders.put(downloadId, "Descargas");
            startDownloadProgressTracking(downloadId, "video " + qualityLabel);
            setStatus("Descarga de video (" + qualityLabel + ") iniciada. Revisa las notificaciones.", false);
        } catch (IllegalArgumentException | IllegalStateException error) {
            setStatus(error.getMessage() == null ? "No se pudo iniciar la descarga de video." : error.getMessage(), true);
        }
    }

    private void downloadSelectedImages(List<String> imageUrls, List<Integer> originalIndices) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            setStatus("No hay imágenes seleccionadas para descargar.", true);
            return;
        }

        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            setStatus("DownloadManager no está disponible en este dispositivo.", true);
            return;
        }

        int startedDownloads = 0;
        String timestamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date());

        for (int i = 0; i < imageUrls.size(); i++) {
            String imageUrl = normalizeUrlCandidate(imageUrls.get(i));
            if (!isHttpsUrl(imageUrl)) {
                continue;
            }

            int originalIndex = (originalIndices != null && i < originalIndices.size()) ? originalIndices.get(i) : i;
            String fileName = "TikTok_Image_" + timestamp + "_" + String.format(Locale.US, "%02d", originalIndex + 1) + ".jpg";
            try {
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(imageUrl))
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(false)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, "TikSave/" + fileName)
                        .setMimeType("image/jpeg");
                request.setTitle(fileName);
                request.setDescription("Descargando en Pictures/TikSave");

                long downloadId = downloadManager.enqueue(request);
                pendingDownloadIds.add(downloadId);
                pendingDownloadFolders.put(downloadId, "Pictures/TikSave");
                startedDownloads++;
            } catch (IllegalArgumentException error) {
                // Continue with the remaining HTTPS images if one URL cannot be enqueued.
            }
        }

        if (startedDownloads == 0) {
            setStatus("No se encontraron imágenes HTTPS válidas para descargar.", true);
            return;
        }

        setStatus("Descarga de " + startedDownloads + " imagen(es) iniciada en Pictures/TikSave.", false);
    }

    private void startAudioDownload() {
        if (currentVideoInfo == null) {
            setStatus("Primero analiza un enlace de TikTok.", true);
            return;
        }

        requestDownloadWithConfirmation("el audio original en MP3", () -> {
            try {
                long downloadId = videoDownloader.downloadAudio(this, currentVideoInfo.getAudioUrl(), currentVideoInfo.getTitle());
                pendingDownloadIds.add(downloadId);
                pendingDownloadFolders.put(downloadId, "Descargas");
                startDownloadProgressTracking(downloadId, "audio");
                setStatus("Descarga de audio iniciada. Revisa las notificaciones.", false);
            } catch (IllegalArgumentException | IllegalStateException error) {
                setStatus(error.getMessage() == null ? "No se pudo iniciar la descarga de audio." : error.getMessage(), true);
            }
        });
    }

    private BroadcastReceiver createDownloadReceiver() {
        return new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) {
                    return;
                }

                long downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                if (downloadId < 0 || !pendingDownloadIds.contains(downloadId)) {
                    return;
                }

                handleDownloadCompleted(downloadId);
            }
        };
    }

    private void registerDownloadReceiver() {
        if (isDownloadReceiverRegistered) {
            return;
        }

        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        ContextCompat.registerReceiver(this, downloadReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        isDownloadReceiverRegistered = true;
    }

    private void unregisterDownloadReceiver() {
        if (!isDownloadReceiverRegistered) {
            return;
        }

        unregisterReceiver(downloadReceiver);
        isDownloadReceiverRegistered = false;
    }

    private void handleDownloadCompleted(long downloadId) {
        pendingDownloadIds.remove(downloadId);
        String downloadFolder = pendingDownloadFolders.remove(downloadId);
        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            if (downloadId == activeDownloadId) {
                stopDownloadProgressTracking();
            }
            setStatus("No se pudo verificar el estado de la descarga.", true);
            return;
        }

        DownloadManager.Query query = new DownloadManager.Query().setFilterById(downloadId);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()) {
                setStatus("No se encontró la descarga finalizada.", true);
                return;
            }

            int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            if (statusColumn < 0) {
                setStatus("No se pudo leer el estado de la descarga.", true);
                return;
            }

            int status = cursor.getInt(statusColumn);
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                if (downloadId == activeDownloadId) {
                    showCompletedProgress();
                }
                setStatus("Descarga completada en " + Objects.requireNonNullElse(downloadFolder, "la carpeta indicada") + ".", false);
            } else if (status == DownloadManager.STATUS_FAILED) {
                int reasonColumn = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                int reason = reasonColumn >= 0 ? cursor.getInt(reasonColumn) : 0;
                if (downloadId == activeDownloadId) {
                    stopDownloadProgressTracking();
                }
                setStatus("La descarga falló (" + mapDownloadReason(reason) + ").", true);
            }
        }
    }

    private String mapDownloadReason(int reason) {
        switch (reason) {
            case DownloadManager.ERROR_INSUFFICIENT_SPACE:
                return "espacio insuficiente en el dispositivo";
            case DownloadManager.ERROR_CANNOT_RESUME:
                return "la descarga no se puede reanudar";
            case DownloadManager.ERROR_DEVICE_NOT_FOUND:
                return "no se encuentra el almacenamiento (SD o USB)";
            case DownloadManager.ERROR_FILE_ALREADY_EXISTS:
                return "el archivo ya existe en la carpeta";
            case DownloadManager.ERROR_FILE_ERROR:
                return "error al escribir el archivo";
            case DownloadManager.ERROR_HTTP_DATA_ERROR:
                return "error de red: datos HTTP corruptos";
            case DownloadManager.ERROR_TOO_MANY_REDIRECTS:
                return "demasiadas redirecciones del servidor";
            case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                return "el servidor devolvió un código no soportado";
            case DownloadManager.ERROR_UNKNOWN:
                return "error desconocido en el sistema";
            default:
                if (reason >= 400 && reason < 500) {
                    return "error del servidor o enlace inválido (HTTP " + reason + ")";
                } else if (reason >= 500) {
                    return "el servidor de TikTok falló (HTTP " + reason + ")";
                }
                return "error inesperado (código " + reason + "). Revisa tu conexión.";
        }
    }

    private boolean isHttpsUrl(String url) {
        String normalizedUrl = normalizeUrlCandidate(url);
        if (normalizedUrl.isEmpty()) {
            return false;
        }
        Uri uri = Uri.parse(normalizedUrl);
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isEmpty();
    }

    private String normalizeUrlCandidate(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            return "";
        }
        return normalized
                .replace("\\/", "/")
                .replace("\\u002F", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&");
    }

    private void hideKeyboard() {
        InputMethodManager inputMethodManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);

        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
        }
    }

    private void startDownloadProgressTracking(long downloadId, String kind) {
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        activeDownloadId = downloadId;
        activeDownloadKind = kind;
        activeDownloadIsAudio = "audio".equalsIgnoreCase(kind);
        activeDownloadPercent = 0;
        isDownloadInProgress = true;
        isCompletedProgressVisible = false;
        analysisProgressBar.setIndeterminate(false);
        analysisProgressBar.setProgress(0);
        refreshProgressBarState();
        updateDownloadButtons();
        progressHandler.removeCallbacks(downloadProgressRunnable);
        progressHandler.post(downloadProgressRunnable);
        setStatus("Descargando " + kind + "... 0%", false);
    }

    private void stopDownloadProgressTracking() {
        isDownloadInProgress = false;
        isCompletedProgressVisible = false;
        activeDownloadId = -1L;
        activeDownloadPercent = -1;
        progressHandler.removeCallbacks(downloadProgressRunnable);
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        refreshProgressBarState();
        updateDownloadButtons();
    }

    private void showCompletedProgress() {
        lastCompletedWasAudio = activeDownloadIsAudio;
        isDownloadInProgress = false;
        isCompletedProgressVisible = true;
        activeDownloadId = -1L;
        activeDownloadPercent = 100;
        progressHandler.removeCallbacks(downloadProgressRunnable);
        analysisProgressBar.setIndeterminate(false);
        analysisProgressBar.setProgress(100, true);
        refreshProgressBarState();
        updateDownloadButtons();
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        progressHandler.postDelayed(hideCompletedProgressRunnable, 1600L);
    }

    private void updateDownloadProgress() {
        if (!isDownloadInProgress || activeDownloadId < 0) {
            return;
        }

        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            stopDownloadProgressTracking();
            return;
        }

        DownloadManager.Query query = new DownloadManager.Query().setFilterById(activeDownloadId);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()) {
                stopDownloadProgressTracking();
                return;
            }

            int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            if (statusColumn < 0) {
                stopDownloadProgressTracking();
                return;
            }

            int status = cursor.getInt(statusColumn);
            if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED || status == DownloadManager.STATUS_PENDING) {
                int downloadedColumn = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                int totalColumn = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                if (downloadedColumn >= 0 && totalColumn >= 0) {
                    long downloaded = cursor.getLong(downloadedColumn);
                    long total = cursor.getLong(totalColumn);
                    if (downloaded >= 0L && total > 0L) {
                        int progress = (int) Math.floor((downloaded * 100.0d) / total);
                        progress = Math.max(0, Math.min(99, progress));
                        activeDownloadPercent = progress;
                        analysisProgressBar.setIndeterminate(false);
                        analysisProgressBar.setProgress(progress, true);
                        updateDownloadButtons();
                        setStatus("Descargando " + activeDownloadKind + "... " + progress + "% ("
                                + formatBytes(downloaded) + " / " + formatBytes(total) + ")", false);
                    } else {
                        activeDownloadPercent = -1;
                        analysisProgressBar.setIndeterminate(true);
                        updateDownloadButtons();
                        setStatus("Descargando " + activeDownloadKind + "...", false);
                    }
                }
                progressHandler.postDelayed(downloadProgressRunnable, 250L);
                return;
            }

            if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
                handleDownloadCompleted(activeDownloadId);
                return;
            }

            progressHandler.postDelayed(downloadProgressRunnable, 250L);
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0d);
        }
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0d * 1024.0d));
    }

    private void refreshProgressBarState() {
        if (isLoading) {
            analysisProgressBar.setIndeterminate(true);
            analysisProgressBar.setVisibility(ProgressBar.VISIBLE);
            return;
        }

        if (isDownloadInProgress || isCompletedProgressVisible) {
            analysisProgressBar.setVisibility(ProgressBar.VISIBLE);
            return;
        }

        analysisProgressBar.setVisibility(ProgressBar.GONE);
    }
}
