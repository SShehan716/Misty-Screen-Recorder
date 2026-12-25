package com.ss.Misty_Screen_Recoder_lite;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

/** Full-screen video player backed by Media3 ExoPlayer. */
public class VideoPlayerActivity extends AppCompatActivity {
    private static final String EXTRA_URI = "extra_uri";
    private static final String EXTRA_TITLE = "extra_title";
    private static final String EXTRA_NAME = "extra_name";

    /** The vault video was closed because the user left the app: lock the vault too. */
    static final int RESULT_LEFT_APP = RESULT_FIRST_USER;

    private static final long WATCHED_MS = 2000;

    private ExoPlayer player;
    private boolean fromVault = false;

    static Intent intent(Context context, RecordingItem item) {
        return intent(context, item.uri, item);
    }

    /** @param uri what to play: the recording, or a vault item's file. */
    static Intent intent(Context context, Uri uri, RecordingItem item) {
        return new Intent(context, VideoPlayerActivity.class)
                .putExtra(EXTRA_URI, uri.toString())
                .putExtra(EXTRA_TITLE, item.title(context))
                .putExtra(EXTRA_NAME, item.displayName);
    }

    static void share(Context context, Uri uri) {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("video/*");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        context.startActivity(Intent.createChooser(share, context.getString(R.string.action_share)));
    }

    @OptIn(markerClass = UnstableApi.class) // getVideoSurfaceView()
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_player);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        String uriString = getIntent().getStringExtra(EXTRA_URI);
        if (uriString == null) {
            Toast.makeText(this, R.string.player_no_video, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        Uri uri = Uri.parse(uriString);

        // The buttons live in player_controls.xml, which PlayerView inflates
        PlayerView playerView = findViewById(R.id.player_view);
        playerView.findViewById(R.id.player_back).setOnClickListener(v -> finish());
        ((TextView) playerView.findViewById(R.id.player_title)).setText(getIntent().getStringExtra(EXTRA_TITLE));
        View trim = playerView.findViewById(R.id.player_trim);
        View share = playerView.findViewById(R.id.player_share);
        if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            trim.setOnClickListener(v ->
                    startActivity(TrimActivity.intent(this, uri, getIntent().getStringExtra(EXTRA_NAME))));
            share.setOnClickListener(v -> share(this, uri));
        } else {
            // A vault video: these would put a copy outside the vault
            fromVault = true;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (playerView.getVideoSurfaceView() instanceof SurfaceView) {
                ((SurfaceView) playerView.getVideoSurfaceView()).setSecure(true);
            }
            trim.setVisibility(View.INVISIBLE);
            share.setVisibility(View.INVISIBLE);
        }

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        player.setMediaItem(MediaItem.fromUri(uri));
        player.setPlayWhenReady(true);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerErrorChanged(androidx.media3.common.PlaybackException error) {
                if (error != null) {
                    Toast.makeText(VideoPlayerActivity.this,
                            getString(R.string.player_error, error.getErrorCodeName()), Toast.LENGTH_LONG).show();
                }
            }
        });
        player.prepare();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) {
            if (isFinishing() && !fromVault && player.getPlayerError() == null
                    && player.getCurrentPosition() >= WATCHED_MS) {
                ReviewPrompt.onRecordingWatched();
            }
            player.pause();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        closeVaultVideo();
    }

    /** Home or Recents. onStop() can come a second or more later. */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        closeVaultVideo();
    }

    private void closeVaultVideo() {
        if (fromVault && !isFinishing() && !isChangingConfigurations()) {
            setResult(RESULT_LEFT_APP);
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
