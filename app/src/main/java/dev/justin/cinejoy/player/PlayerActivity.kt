package dev.justin.cinejoy.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import dev.justin.cinejoy.R

/**
 * Fullscreen playback screen. Owns an [ExoPlayer] built by [PlaybackEngine],
 * supports Picture-in-Picture (API 26+) and remembers resume positions per URL
 * for the lifetime of the process.
 */
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"

        private const val CONTROLLER_TIMEOUT_MS = 4000
        private val PIP_ASPECT_RATIO = Rational(16, 9)
        private const val KEY_PLAY_WHEN_READY = "play_when_ready"

        /** url -> last playback position in ms (process lifetime). */
        private val resumePositions = LinkedHashMap<String, Long>()

        /** Entry point used by the rest of the app. */
        fun start(ctx: Context, title: String, url: String) {
            val intent = Intent(ctx, PlayerActivity::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_URL, url)
            ctx.startActivity(intent)
        }
    }

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var titleView: TextView
    private lateinit var errorContainer: ViewGroup
    private lateinit var errorMessage: TextView
    private lateinit var retryButton: Button
    private lateinit var insetsController: WindowInsetsControllerCompat

    private var url: String = ""
    private var sourceTitle: String = ""
    private var playWhenReady = true
    private var inPipMode = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // Keep the screen on only while actually playing.
            if (isPlaying) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                resumePositions.remove(url)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            showError(error.message ?: error.errorCodeName)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        url = intent.getStringExtra(EXTRA_URL).orEmpty()
        sourceTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (url.isEmpty()) {
            finish()
            return
        }

        playerView = findViewById(R.id.player_view)
        titleView = findViewById(R.id.player_title)
        errorContainer = findViewById(R.id.error_container)
        errorMessage = findViewById(R.id.error_message)
        retryButton = findViewById(R.id.btn_retry)

        titleView.text = sourceTitle
        titleView.visibility = View.VISIBLE

        playerView.setShowNextButton(false)
        playerView.setShowPreviousButton(false)
        playerView.setControllerShowTimeoutMs(CONTROLLER_TIMEOUT_MS)

        insetsController = WindowInsetsControllerCompat(window, window.decorView)
        hideSystemBars()

        retryButton.setOnClickListener {
            errorContainer.visibility = View.GONE
            playWhenReady = true
            startPlayback()
        }

        if (savedInstanceState != null) {
            // Recreated after config change: player is rebuilt in onStart.
            playWhenReady = savedInstanceState.getBoolean(KEY_PLAY_WHEN_READY, true)
        }
    }

    override fun onStart() {
        super.onStart()
        if (player == null) startPlayback()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onPause() {
        super.onPause()
        savePosition()
    }

    override fun onStop() {
        super.onStop()
        // Keep playing while in PiP; otherwise release.
        if (!inPipMode) releasePlayer()
    }

    override fun onDestroy() {
        super.onDestroy()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PLAY_WHEN_READY, playWhenReady)
    }

    // --- PiP -----------------------------------------------------------------

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            player?.isPlaying == true &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(PIP_ASPECT_RATIO)
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: IllegalStateException) {
                // PiP not available right now; fall through to normal backgrounding.
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            // Hide the overlay chrome while in PiP.
            playerView.useController = false
            titleView.visibility = View.GONE
        } else {
            playerView.useController = true
            titleView.visibility = View.VISIBLE
            if (player == null) startPlayback()
        }
    }

    // --- Playback ------------------------------------------------------------

    private fun startPlayback() {
        releasePlayer()
        val newPlayer = PlaybackEngine.buildPlayer(this)
        newPlayer.addListener(playerListener)
        player = newPlayer
        playerView.player = newPlayer
        resumePositions[url]?.let { newPlayer.seekTo(it) }
        newPlayer.setMediaSource(PlaybackEngine.buildMediaSource(this, url))
        newPlayer.playWhenReady = playWhenReady
        newPlayer.prepare()
    }

    private fun savePosition() {
        val p = player ?: return
        val pos = p.currentPosition
        if (pos > 0L && p.playbackState != Player.STATE_ENDED) {
            resumePositions[url] = pos
        }
    }

    private fun releasePlayer() {
        player?.let { p ->
            savePosition()
            p.removeListener(playerListener)
            playerView.player = null
            p.release()
        }
        player = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun showError(message: String) {
        playWhenReady = false
        errorMessage.text = message
        errorContainer.visibility = View.VISIBLE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
