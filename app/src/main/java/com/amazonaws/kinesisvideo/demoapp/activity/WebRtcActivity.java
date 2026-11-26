package com.amazonaws.kinesisvideo.demoapp.activity;

import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_CAMERA_FRONT_FACING;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_CHANNEL_ARN;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_CLIENT_ID;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_ICE_SERVER_PASSWORD;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_ICE_SERVER_URI;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_ICE_SERVER_USER_NAME;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_IS_MASTER;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_REGION;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_SEND_AUDIO;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_SEND_VIDEO;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_STREAM_ARN;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_WEBRTC_ENDPOINT;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_WSS_ENDPOINT;
import static com.amazonaws.kinesisvideo.demoapp.fragment.StreamWebRtcConfigurationFragment.KEY_USE_DUAL_STACK_ENDPOINTS;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.os.Bundle;
import android.net.Uri;
import android.content.ContentValues;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.AWSSessionCredentials;
import com.amazonaws.kinesisvideo.demoapp.KinesisVideoWebRtcDemoApp;
import com.amazonaws.kinesisvideo.demoapp.R;
import com.amazonaws.kinesisvideo.signaling.SignalingListener;
import com.amazonaws.kinesisvideo.signaling.model.Event;
import com.amazonaws.kinesisvideo.signaling.model.Message;
import com.amazonaws.kinesisvideo.signaling.okhttp.SignalingServiceWebSocketClient;
import com.amazonaws.kinesisvideo.utils.AwsV4Signer;
import com.amazonaws.kinesisvideo.utils.Constants;
import com.amazonaws.kinesisvideo.webrtc.KinesisVideoPeerConnection;
import com.amazonaws.kinesisvideo.webrtc.KinesisVideoSdpObserver;
import com.amazonaws.regions.Region;
import com.amazonaws.services.kinesisvideowebrtcstorage.AWSKinesisVideoWebRTCStorageClient;
import com.amazonaws.services.kinesisvideowebrtcstorage.model.JoinStorageSessionRequest;
import com.amazonaws.services.kinesisvideowebrtcstorage.model.JoinStorageSessionAsViewerRequest;
import com.google.common.base.Strings;

import org.webrtc.AudioSource;
import org.webrtc.AudioTrack;
import org.webrtc.Camera1Enumerator;
import org.webrtc.CameraEnumerator;
import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.Logging;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnection.IceServer;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RTCStats;
import org.webrtc.SessionDescription;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoCapturer;
import org.webrtc.VideoCodecInfo;
import org.webrtc.VideoDecoderFactory;
import org.webrtc.VideoEncoderFactory;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.webrtc.audio.JavaAudioDeviceModule;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class WebRtcActivity extends AppCompatActivity {
    private static final String TAG = "KVSWebRtcActivity";
    private static final String AudioTrackID = "KvsAudioTrack";
    private static final String VideoTrackID = "KvsVideoTrack";
    private static final String LOCAL_MEDIA_STREAM_LABEL = "KvsLocalMediaStream";

    private static final int VIDEO_SIZE_WIDTH = 1800;
    private static final int VIDEO_SIZE_HEIGHT = 3200;
    private static final int VIDEO_FPS = 60;

    // private static final int VIDEO_SIZE_WIDTH = 400;
    // private static final int VIDEO_SIZE_HEIGHT = 300;
    // private static final int VIDEO_FPS = 30;

    private static final String CHANNEL_ID = "WebRtcDataChannel";
    private static final boolean ENABLE_INTEL_VP8_ENCODER = true;
    private static final boolean ENABLE_H264_HIGH_PROFILE = true;

    private static volatile SignalingServiceWebSocketClient client;
    private PeerConnectionFactory peerConnectionFactory;

    private VideoSource videoSource;
    private VideoTrack localVideoTrack;

    private AudioManager audioManager;
    private int originalAudioMode;
    private boolean originalSpeakerphoneOn;

    private AudioTrack localAudioTrack;

    private SurfaceViewRenderer localView;
    private SurfaceViewRenderer remoteView;

    private PeerConnection localPeer;

    private EglBase rootEglBase = null;
    private VideoCapturer videoCapturer;

    private final List<IceServer> peerIceServers = new ArrayList<>();

    private boolean gotException = false;
    private boolean codecValidationFailed = false;

    private String recipientClientId;

    private int mNotificationId = 0;

    private boolean master = true;
    private boolean isAudioSent = false;
    private boolean isVideoSent = false; //See https://docs.aws.amazon.com/kinesisvideostreams/latest/dg/API_webrtc_JoinStorageSessionAsViewer.html

    private EditText dataChannelText = null;
    private Button sendDataChannelButton = null;
    private TextView webrtcStatsText = null;
    private Button startStatsButton = null;

    private volatile String bannerConnectionState = "INITIALIZING";
    private volatile String bannerLatencyMs = "--";
    private volatile String bannerVideoRateKbps = "--";
    private volatile String bannerVideoJitterMs = "--";
    private volatile String bannerAudioRateKbps = "--";
    private volatile String bannerAudioJitterMs = "--";
    private volatile String bannerLocalAddress = "--";
    private volatile String bannerRemoteAddress = "--";
    private volatile String bannerPathType = "UNDEFINED";
    private volatile String bannerVideoResolution = VIDEO_SIZE_WIDTH + "x" + VIDEO_SIZE_HEIGHT;
    private volatile String bannerVideoFps = String.valueOf(VIDEO_FPS);
    private PeerConnection.IceConnectionState currentIceConnectionState = PeerConnection.IceConnectionState.NEW;

    private double lastVideoTimestampUs = -1d;
    private long lastVideoBytes = -1L;
    private double lastAudioTimestampUs = -1d;
    private long lastAudioBytes = -1L;

    private JSONArray manualStatsJson = null;
    private long manualStatsStartTimeMs = 0L;
    private long manualLastVideoBytes = -1L;
    private double manualLastVideoTimestampUs = -1d;
    private long manualLastAudioBytes = -1L;
    private double manualLastAudioTimestampUs = -1d;
    private double manualLastLatencyMs = -1d;
    private long manualBasePacketsLost = -1L;
    private long manualBasePacketsReceived = -1L;
    private long manualBasePacketsSent = -1L;
    private ScheduledFuture<?> manualStatsStopFuture = null;

    private String mChannelArn;
    private String mClientId;

    private String webrtcEndpoint;
    private boolean useDualStackEndpoints;
    private String mStreamArn;

    private String mWssEndpoint;
    private String mRegion;

    private boolean mCameraFacingFront = true;

    private AWSCredentials mCreds = null;

    /**
     * Prints WebRTC stats to the debug console every so often.
     */
    private final ScheduledExecutorService printStatsExecutor = Executors.newSingleThreadScheduledExecutor();
    private final ScheduledExecutorService manualStatsExecutor = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> manualStatsFuture = null;
    private volatile boolean manualStatsCollecting = false;

    /**
     * Mapping of established peer connections to the peer's sender id. In other words, if an SDP
     * offer/answer for a peer connection has been received and sent, the PeerConnection is added
     * to this map.
     */
    private final HashMap<String, PeerConnection> peerConnectionFoundMap = new HashMap<>();

    /**
     * Only used when we are master. Mapping of the peer's sender id to its received ICE candidates.
     * Since we can receive ICE Candidates before we have sent the answer, we hold ICE candidates in
     * this queue until after we send the answer and the peer connection is established.
     */
    private final HashMap<String, Queue<IceCandidate>> pendingIceCandidatesMap = new HashMap<>();

    private void initWsConnection() {

        // See https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/kvswebrtc-websocket-apis-2.html
        final String masterEndpoint = mWssEndpoint + "?" + Constants.CHANNEL_ARN_QUERY_PARAM + "=" + mChannelArn;

        // See https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/kvswebrtc-websocket-apis-1.html
        final String viewerEndpoint = mWssEndpoint + "?" + Constants.CHANNEL_ARN_QUERY_PARAM + "=" + mChannelArn + "&" + Constants.CLIENT_ID_QUERY_PARAM + "=" + mClientId;

        runOnUiThread(() -> mCreds = KinesisVideoWebRtcDemoApp.getCredentialsProvider().getCredentials());

        final URI signedUri;
        if (master) {
            signedUri = getSignedUri(masterEndpoint);
        } else {
            signedUri = getSignedUri(viewerEndpoint);
        }

        if (signedUri == null) {
            gotException = true;
            return;
        }

        if (master || isStorageSession()) {
            // Create peer connection for masters and viewers using storage session
            createLocalPeerConnection();
        }

        final String wsHost = signedUri.toString();

        // Step 10. Create Signaling Client Event Listeners.
        //          When we receive messages, we need to take the appropriate action.
        final SignalingListener signalingListener = new SignalingListener() {

            @Override
            public void onSdpOffer(final Event offerEvent) {
                Log.d(TAG, "Received SDP Offer: Setting Remote Description ");
                final String sdp = Event.parseOfferEvent(offerEvent);
                localPeer.setRemoteDescription(new KinesisVideoSdpObserver(), new SessionDescription(SessionDescription.Type.OFFER, sdp));
                recipientClientId = offerEvent.getSenderClientId();
                Log.d(TAG, "Received SDP offer for client ID: " + recipientClientId + ". Creating answer");
                createSdpAnswer();

                if (master && isStorageSession()) {
                    runOnUiThread(() -> Toast.makeText(getApplicationContext(), "Media is being recorded to " + mStreamArn, Toast.LENGTH_LONG).show());
                    Log.i(TAG, "Media is being recorded to " + mStreamArn);
                }
            }

            @Override
            public void onSdpAnswer(final Event answerEvent) {
                Log.d(TAG, "SDP answer received from signaling");
                final String sdp = Event.parseSdpEvent(answerEvent);
                final SessionDescription sdpAnswer = new SessionDescription(SessionDescription.Type.ANSWER, sdp);

                localPeer.setRemoteDescription(new KinesisVideoSdpObserver(), sdpAnswer);
                
                String answerClientId = answerEvent.getSenderClientId();
                Log.d(TAG, "Answer Client ID: " + answerClientId);
                peerConnectionFoundMap.put(answerClientId, localPeer);
                handlePendingIceCandidates(answerClientId);
            }

            @Override
            public void onIceCandidate(final Event message) {
                Log.d(TAG, "Received ICE candidate from remote");
                final IceCandidate iceCandidate = Event.parseIceCandidate(message);
                if (iceCandidate != null) {
                    checkAndAddIceCandidate(message, iceCandidate);
                } else {
                    Log.e(TAG, "Invalid ICE candidate: " + message);
                }
            }

            @Override
            public void onError(final Event errorMessage) {
                Log.e(TAG, "Received error message: " + errorMessage);
            }

            @Override
            public void onException(final Exception e) {
                Log.e(TAG, "Signaling client returned exception: " + e.getMessage());
                gotException = true;
            }
        };


        // Step 11. Create SignalingServiceWebSocketClient.
        //          This is the actual client that is used to send messages over the signaling channel.
        //          SignalingServiceWebSocketClient will attempt to open the connection in its constructor.
        try {
            client = new SignalingServiceWebSocketClient(wsHost, signalingListener, Executors.newFixedThreadPool(10));

            Log.d(TAG, "Client connection " + (client.isOpen() ? "Successful" : "Failed"));
        } catch (final Exception e) {
            Log.e(TAG, "Exception with websocket client: " + e);
            gotException = true;
            return;
        }

        if (isValidClient()) {

            Log.d(TAG, "Client connected to Signaling service " + client.isOpen());

            // If webrtc endpoint is non-null ==> Ingest media was checked
            if (isStorageSession()) {
                new Thread(() -> {
                    try {
                        final AWSKinesisVideoWebRTCStorageClient storageClient =
                                new AWSKinesisVideoWebRTCStorageClient(
                                        KinesisVideoWebRtcDemoApp.getCredentialsProvider().getCredentials());
                        configureStorageClient(storageClient);
                        joinStorageSession(storageClient);
                    } catch (Exception ex) {
                        Log.e(TAG, "Error sending join storage session request!", ex);
                        runOnUiThread(() -> {
                            new AlertDialog.Builder(WebRtcActivity.this)
                                        .setTitle("Storage session Error")
                                        .setMessage("Error sending join storage session request: " + ex.getMessage())
                                        .setPositiveButton("OK", (dialog, which) -> {
                                            dialog.dismiss();
                                            finish();
                                        })
                                        .show();
                        });
                        return; //prevent any code after from executing                           
                    }
                }).start();
            }
            
            if (!master) {
                // Only create SDP offer for Viewer participant without storage
                if (!isStorageSession()) {
                    Log.d(TAG, "Signaling service is connected: " +
                            "Sending offer as P2P viewer"); // Direct viewer
                    createSdpOffer();
                } else {
                    Log.d(TAG, "Multi-viewer participant: Waiting for offer from storage agent");
                    // Storage agent will send the offer, viewer just waits
                }
            }
        } else {
            Log.e(TAG, "Error in connecting to signaling service");
            gotException = true;
        }
    }

    private boolean isValidClient() {
        return client != null && client.isOpen();
    }

    private void configureStorageClient(final AWSKinesisVideoWebRTCStorageClient storageClient) {
        storageClient.setRegion(Region.getRegion(mRegion));
        storageClient.setSignerRegionOverride(mRegion);
        storageClient.setServiceNameIntern("kinesisvideo");
        storageClient.setEndpoint(webrtcEndpoint);
    }

    private void joinStorageSession(AWSKinesisVideoWebRTCStorageClient storageClient) {
        if (master) {
            joinAsMaster(storageClient);
        } else {
            joinAsViewer(storageClient);
        }
    }

    private void joinAsMaster(AWSKinesisVideoWebRTCStorageClient storageClient) {
        JoinStorageSessionRequest request = new JoinStorageSessionRequest()
                .withChannelArn(mChannelArn);
        storageClient.joinStorageSession(request);
        Log.i(TAG, "Master: Join storage session request sent for channel: " + mChannelArn);
    }

    private void joinAsViewer(AWSKinesisVideoWebRTCStorageClient storageClient) {
        JoinStorageSessionAsViewerRequest request = new JoinStorageSessionAsViewerRequest()
                .withChannelArn(mChannelArn)
                .withClientId(mClientId);
        storageClient.joinStorageSessionAsViewer(request);
        Log.i(TAG, "Viewer: Join storage session request sent for channel: " + mChannelArn);
    }

    private boolean isStorageViewer() {
        return !master && webrtcEndpoint != null;
    }

    private boolean isStorageSession() {
        return webrtcEndpoint != null;
    }
    
    private boolean checkCodecSupport() {
        // Need to create temporary EglBase for codec checking
        final EglBase tempEglBase = EglBase.create();
        
        final VideoDecoderFactory vdf = new DefaultVideoDecoderFactory(tempEglBase.getEglBaseContext());
        boolean hasH264Decoder = false;
        for (final VideoCodecInfo videoCodecInfo : vdf.getSupportedCodecs()) {
            if ("H264".equalsIgnoreCase(videoCodecInfo.name)) {
                hasH264Decoder = true;
                break;
            }
        }
        
        final VideoEncoderFactory vef = new DefaultVideoEncoderFactory(tempEglBase.getEglBaseContext(),
                ENABLE_INTEL_VP8_ENCODER, ENABLE_H264_HIGH_PROFILE);
        boolean hasH264Encoder = false;
        for (final VideoCodecInfo videoCodecInfo : vef.getSupportedCodecs()) {
            if ("H264".equalsIgnoreCase(videoCodecInfo.name)) {
                hasH264Encoder = true;
                break;
            }
        }
        
        tempEglBase.release();
        
        // Check H.264 encoder support for master with ingest media
        if (master && isStorageSession() && !hasH264Encoder) {
            codecValidationFailed = true;
            new AlertDialog.Builder(this)
                    .setTitle("Codec Not Supported")
                    .setMessage("This device does not have H.264 encoder support required for WebRTC ingestion.")
                    .setPositiveButton("OK", (dialog, which) -> finish())
                    .show();
            return true;
        }
        
        // Check H.264 decoder support for viewer with storage session
        if (isStorageViewer() && !hasH264Decoder) {
            codecValidationFailed = true;
            new AlertDialog.Builder(this)
                    .setTitle("Codec Not Supported")
                    .setMessage("This device does not have H.264 decoder support required for WebRTC ingestion.")
                    .setPositiveButton("OK", (dialog, which) -> finish())
                    .show();
            return true;
        }
        
        return false; // Codec supported, continue
    }

    /**
     * Called once the peer connection is established. Checks the pending ICE candidate queue to see
     * if we have received any before we finished sending the SDP answer. If so, add those ICE
     * candidates to the peer connection belonging to this clientId.
     *
     * @param clientId The sender client id of the peer whose peer connection was just established.
     * @see #pendingIceCandidatesMap
     */
    private void handlePendingIceCandidates(final String clientId) {
        // Add any pending ICE candidates from the queue for the client ID
        Log.d(TAG, "Pending ice candidates found? " + pendingIceCandidatesMap.get(clientId));
        final Queue<IceCandidate> pendingIceCandidatesQueueByClientId = pendingIceCandidatesMap.get(clientId);
        
        while (pendingIceCandidatesQueueByClientId != null && !pendingIceCandidatesQueueByClientId.isEmpty()) {
            final IceCandidate iceCandidate = pendingIceCandidatesQueueByClientId.peek();
            final PeerConnection peer = peerConnectionFoundMap.get(clientId);
            
            if (peer != null) {
                final boolean addIce = peer.addIceCandidate(iceCandidate);
                Log.d(TAG, "Added ice candidate after SDP exchange " + iceCandidate + " " + (addIce ? "Successfully" : "Failed"));
            }
            // After sending pending ICE candidates, the client ID's peer connection need not be tracked
            pendingIceCandidatesQueueByClientId.remove();
        }
        
        pendingIceCandidatesMap.remove(clientId);
    }

    private void checkAndAddIceCandidate(final Event message, final IceCandidate iceCandidate) {
        // If answer/offer is not received, it means peer connection is not found. Hold the received ICE candidates in the map.
        // Once the peer connection is found, add them directly instead of adding it to the queue.
        String senderClientId = message.getSenderClientId();
        
        if (!peerConnectionFoundMap.containsKey(senderClientId)) {
            Log.d(TAG, "SDP exchange is not complete. Ice candidate " + iceCandidate + " + added to pending queue");

            // If the entry for the client ID already exists (in case of subsequent ICE candidates), update the queue
            final Queue<IceCandidate> pendingIceCandidatesQueueByClientId;
            if (pendingIceCandidatesMap.containsKey(senderClientId)) {
                pendingIceCandidatesQueueByClientId = pendingIceCandidatesMap.get(senderClientId);
            } else {
                pendingIceCandidatesQueueByClientId = new LinkedList<>();
            }

            if (pendingIceCandidatesQueueByClientId != null) {
                pendingIceCandidatesQueueByClientId.add(iceCandidate);
                pendingIceCandidatesMap.put(senderClientId, pendingIceCandidatesQueueByClientId);
            }
        } 
        // This is the case where peer connection is established and ICE candidates are received for the established connection
        else {
            Log.d(TAG, "Peer connection found already");
            // Remote sent us ICE candidates, add to local peer connection
            final PeerConnection peer = peerConnectionFoundMap.get(senderClientId);
            if (peer != null){
                final boolean addIce = peer.addIceCandidate(iceCandidate);
                Log.d(TAG, "Added ice candidate " + iceCandidate + " " + (addIce ? "Successfully" : "Failed"));
            }
        }
    }

    @Override
    protected void onDestroy() {
        Thread.setDefaultUncaughtExceptionHandler(null);
        printStatsExecutor.shutdownNow();
        manualStatsExecutor.shutdownNow();

        if (audioManager != null) {
            audioManager.setMode(originalAudioMode);
            audioManager.setSpeakerphoneOn(originalSpeakerphoneOn);
        }

        if (rootEglBase != null) {
            rootEglBase.release();
            rootEglBase = null;
        }

        if (remoteView != null) {
            remoteView.release();
            remoteView = null;
        }

        if (localPeer != null) {
            localPeer.dispose();
            localPeer = null;
        }

        if (videoSource != null) {
            videoSource.dispose();
            videoSource = null;
        }

        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Log.e(TAG, "Failed to stop webrtc video capture. ", e);
            }
            videoCapturer = null;
        }

        if (localView != null) {
            localView.release();
            localView = null;
        }

        if (client != null) {
            client.disconnect();
            client = null;
        }
        peerConnectionFoundMap.clear();
        pendingIceCandidatesMap.clear();

        finish();

        super.onDestroy();
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);

        // Skip WebRTC initialization if codec validation failed
        if (codecValidationFailed) {
            return;
        }

        // Start websocket after adding local audio/video tracks
        initWsConnection();

        if (!gotException && isValidClient()) {
            Toast.makeText(this, "Signaling Connected", Toast.LENGTH_LONG).show();
        } else {
            notifySignalingConnectionFailed();
        }
    }

    private void notifySignalingConnectionFailed() {
        finish();
        Toast.makeText(this, "Connection error to signaling", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
		// package:mine 

        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        final Intent intent = getIntent();
        mChannelArn = intent.getStringExtra(KEY_CHANNEL_ARN);
        mStreamArn = intent.getStringExtra(KEY_STREAM_ARN);
        mWssEndpoint = intent.getStringExtra(KEY_WSS_ENDPOINT);
        webrtcEndpoint = intent.getStringExtra(KEY_WEBRTC_ENDPOINT);
        useDualStackEndpoints = intent.getBooleanExtra(KEY_USE_DUAL_STACK_ENDPOINTS, false);

        mClientId = intent.getStringExtra(KEY_CLIENT_ID);
        // If no client identifier is present, a random one will be created.
        if (Strings.isNullOrEmpty(mClientId)) {
            mClientId = UUID.randomUUID().toString();
        }
        master = intent.getBooleanExtra(KEY_IS_MASTER, true);
        isAudioSent = intent.getBooleanExtra(KEY_SEND_AUDIO, false);
        isVideoSent = intent.getBooleanExtra(KEY_SEND_VIDEO, false);
        ArrayList<String> mUserNames = intent.getStringArrayListExtra(KEY_ICE_SERVER_USER_NAME);
        ArrayList<String> mPasswords = intent.getStringArrayListExtra(KEY_ICE_SERVER_PASSWORD);
        ArrayList<List<String>> mUrisList = (ArrayList<List<String>>) intent.getSerializableExtra(KEY_ICE_SERVER_URI);
        mRegion = intent.getStringExtra(KEY_REGION);
        mCameraFacingFront = intent.getBooleanExtra(KEY_CAMERA_FRONT_FACING, true);

        rootEglBase = EglBase.create();


        //TODO: add ui to control TURN only option

        String stunDomain = useDualStackEndpoints
                ? "api.aws"
                : "amazonaws.com";
        String stunUrl = String.format(
                "stun:stun.kinesisvideo.%s.%s:443",
                mRegion,
                stunDomain
        );
        final IceServer stun = IceServer
                .builder(stunUrl)
                .createIceServer();

        peerIceServers.add(stun);

        if (mUrisList != null) {
            for (int i = 0; i < mUrisList.size(); i++) {
                final String turnServer = mUrisList.get(i).toString();
                if (mUserNames != null && mPasswords != null) {
                    final IceServer iceServer = IceServer.builder(turnServer.replace("[", "").replace("]", ""))
                            .setUsername(mUserNames.get(i))
                            .setPassword(mPasswords.get(i))
                            .createIceServer();
                    Log.d(TAG, "IceServer details (TURN) = " + iceServer.toString());
                    peerIceServers.add(iceServer);
                }
            }
        }

        setContentView(R.layout.activity_webrtc_main);

        PeerConnectionFactory.initialize(PeerConnectionFactory
                .InitializationOptions
                .builder(this)
                .createInitializationOptions());
                
        // Codec validation after WebRTC initialization but before UI setup
        if (checkCodecSupport()) {
            return; // Codec not supported, dialog shown, don't proceed
        }

        final VideoDecoderFactory vdf = new DefaultVideoDecoderFactory(rootEglBase.getEglBaseContext());
        Log.d(TAG, "Available decoders on this device:");
        for (final VideoCodecInfo videoCodecInfo : vdf.getSupportedCodecs()) {
            Log.d(TAG, videoCodecInfo.name);
        }
        
        final VideoEncoderFactory vef = new DefaultVideoEncoderFactory(rootEglBase.getEglBaseContext(),
                ENABLE_INTEL_VP8_ENCODER, ENABLE_H264_HIGH_PROFILE);
        Log.d(TAG, "Available encoders on this device:");
        for (final VideoCodecInfo videoCodecInfo : vef.getSupportedCodecs()) {
            Log.d(TAG, videoCodecInfo.name);
        }
        
        peerConnectionFactory =
                PeerConnectionFactory.builder()
                        .setVideoDecoderFactory(vdf)
                        .setVideoEncoderFactory(vef)
                        .setAudioDeviceModule(JavaAudioDeviceModule.builder(getApplicationContext())
                                .createAudioDeviceModule())
                        .createPeerConnectionFactory();

        // Enable Google WebRTC debug logs
        Logging.enableLogToDebugOutput(Logging.Severity.LS_INFO);

        // Create local media only for masters that are allowed to transmit
        boolean shouldCreateVideo = isVideoSent && !isStorageViewer() && master;

        if (shouldCreateVideo) {
            videoCapturer = createVideoCapturer();

            // Local video view
            localView = findViewById(R.id.local_view);
            localView.init(rootEglBase.getEglBaseContext(), null);
            localView.setEnableHardwareScaler(true);

            videoSource = peerConnectionFactory.createVideoSource(false);
            SurfaceTextureHelper surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().getName(), rootEglBase.getEglBaseContext());
            videoCapturer.initialize(surfaceTextureHelper, this.getApplicationContext(), videoSource.getCapturerObserver());

            localVideoTrack = peerConnectionFactory.createVideoTrack(VideoTrackID, videoSource);
            localVideoTrack.addSink(localView);
            
            // Start capturing video
            videoCapturer.startCapture(VIDEO_SIZE_WIDTH, VIDEO_SIZE_HEIGHT, VIDEO_FPS);
            localVideoTrack.setEnabled(true);
        } else {
            Log.d(TAG, master ? "Viewer role detected - skipping local video track creation" : "Storage session viewer - skipping video track creation");
            // Still initialize local view for UI consistency
            localView = findViewById(R.id.local_view);
            localView.init(rootEglBase.getEglBaseContext(), null);
        }

        // Hide local view when the peer is not transmitting media
        if (!master || !isVideoSent) {
            localView.setVisibility(View.GONE);
        }

        if (master && isAudioSent) {
            AudioSource audioSource = peerConnectionFactory.createAudioSource(new MediaConstraints());
            localAudioTrack = peerConnectionFactory.createAudioTrack(AudioTrackID, audioSource);
            localAudioTrack.setEnabled(true);
        }

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        originalAudioMode = audioManager.getMode();
        originalSpeakerphoneOn = audioManager.isSpeakerphoneOn();



        remoteView = findViewById(R.id.remote_view);
        remoteView.init(rootEglBase.getEglBaseContext(), null);
        remoteView.setVisibility(master ? View.GONE : View.VISIBLE);

        webrtcStatsText = findViewById(R.id.webrtc_stats_text);
        renderStatsBanner();

        startStatsButton = findViewById(R.id.start_stats_button);
        if (startStatsButton != null) {
            startStatsButton.setVisibility(View.GONE);
            startStatsButton.setOnClickListener(v -> {
                if (manualStatsCollecting) {
                    finishManualStatsCollection();
                } else {
                    startManualStatsCollection();
                }
            });
        }
        updateManualStatsButtonState();

        dataChannelText = findViewById(R.id.data_channel_text);
        sendDataChannelButton = findViewById(R.id.send_data_channel_text);
        // Disable data channel functionality when WebRTC Storage Session is enabled
        if (isStorageSession()) {
            dataChannelText.setVisibility(View.GONE);
            sendDataChannelButton.setVisibility(View.GONE);
        }

        createNotificationChannel();
    }

    private VideoCapturer createVideoCapturer() {

        final VideoCapturer videoCapturer;

        Logging.d(TAG, "Create camera");
        videoCapturer = createCameraCapturer(new Camera1Enumerator(false));

        return videoCapturer;
    }

    private VideoCapturer createCameraCapturer(CameraEnumerator enumerator) {

        final String[] deviceNames = enumerator.getDeviceNames();

        Logging.d(TAG, "Enumerating cameras");

        for (String deviceName : deviceNames) {

            if (mCameraFacingFront ? enumerator.isFrontFacing(deviceName) : enumerator.isBackFacing(deviceName)) {

                Logging.d(TAG, "Camera created");
                VideoCapturer videoCapturer = enumerator.createCapturer(deviceName, null);

                if (videoCapturer != null) {
                    return videoCapturer;
                }
            }
        }

        return null;
    }

    private void createLocalPeerConnection() {

        final PeerConnection.RTCConfiguration rtcConfig = new PeerConnection.RTCConfiguration(peerIceServers);

        rtcConfig.bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE;
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        rtcConfig.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
        rtcConfig.keyType = PeerConnection.KeyType.ECDSA;
        rtcConfig.rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE;
        rtcConfig.tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED;

        // Step 8. Create RTCPeerConnection.
        //         The RTCPeerConnection is the primary interface for WebRTC communications in the Web.
        //         We also configure the Add Peer Connection Event Listeners here.
        localPeer = peerConnectionFactory.createPeerConnection(rtcConfig, new KinesisVideoPeerConnection() {

            @Override
            public void onIceCandidate(final IceCandidate iceCandidate) {
                super.onIceCandidate(iceCandidate);
                final Message message = createIceCandidateMessage(iceCandidate);
                Log.d(TAG, "Sending IceCandidate to remote peer " + iceCandidate);
                client.sendIceCandidate(message);  /* Send to Peer */
            }

            @Override
            public void onAddStream(final MediaStream mediaStream) {

                super.onAddStream(mediaStream);
                if (!master) {
                    Log.d(TAG, "Adding remote video stream (and audio) to the view");
                    addRemoteStreamToVideoView(mediaStream);
                } else {
                    Log.d(TAG, "Master role detected - skipping remote stream rendering");
                }
            }

            @Override
            public void onIceConnectionChange(final PeerConnection.IceConnectionState iceConnectionState) {
                super.onIceConnectionChange(iceConnectionState);
                updateBannerConnectionState(iceConnectionState);
                if (iceConnectionState == PeerConnection.IceConnectionState.FAILED) {
                    runOnUiThread(() -> Toast.makeText(getApplicationContext(), "Connection to peer failed!", Toast.LENGTH_LONG).show());
                } else if (iceConnectionState == PeerConnection.IceConnectionState.CONNECTED) {
                    runOnUiThread(() -> Toast.makeText(getApplicationContext(), "Connected to peer!", Toast.LENGTH_LONG).show());
                }
            }



            @Override
            public void onDataChannel(final DataChannel dataChannel) {
                super.onDataChannel(dataChannel);

                dataChannel.registerObserver(new DataChannel.Observer() {
                    @Override
                    public void onBufferedAmountChange(long l) {
                        // no op on receiver side
                    }

                    @Override
                    public void onStateChange() {
                        Log.d(TAG, "Remote Data Channel onStateChange: state: " + dataChannel.state().toString());
                    }

                    @Override
                    public void onMessage(DataChannel.Buffer buffer) {
                        runOnUiThread(() -> {
                            final byte[] bytes;
                            if (buffer.data.hasArray()) {
                                bytes = buffer.data.array();
                            } else {
                                bytes = new byte[buffer.data.remaining()];
                                buffer.data.get(bytes);
                            }

                            final NotificationCompat.Builder builder = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                                    .setSmallIcon(R.mipmap.ic_launcher)
                                    .setLargeIcon(BitmapFactory.decodeResource(getApplicationContext().getResources(),
                                            R.mipmap.ic_launcher))
                                    .setContentTitle("Message from Peer!")
                                    .setContentText(new String(bytes, Charset.defaultCharset()))
                                    .setPriority(NotificationCompat.PRIORITY_MAX)
                                    .setAutoCancel(true);
                            final NotificationManagerCompat notificationManager = NotificationManagerCompat.from(getApplicationContext());

                            // notificationId is a unique int for each notification that you must define
                            if (ActivityCompat.checkSelfPermission(getApplicationContext(), Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                                notificationManager.notify(mNotificationId++, builder.build());
                            }

                            Toast.makeText(getApplicationContext(), "New message from peer, check notification.", Toast.LENGTH_SHORT).show();
                        });
                    }
                });
            }
        });

        if (localPeer != null) {
            printStatsExecutor.scheduleWithFixedDelay(() -> localPeer.getStats(rtcStatsReport -> {
                final Map<String, RTCStats> statsMap = rtcStatsReport.getStatsMap();
                for (final Map.Entry<String, RTCStats> entry : statsMap.entrySet()) {
                    Log.d(TAG, "Stats: " + entry.getKey() + ", " + entry.getValue());
                }
                updateBannerStats(statsMap);
            }), 0, 1, TimeUnit.SECONDS);
        }

        addDataChannelToLocalPeer();
        addStreamToLocalPeer();
    }

    private void updateBannerConnectionState(final PeerConnection.IceConnectionState state) {
        switch (state) {
            case NEW:
                bannerConnectionState = "INITIALIZING";
                break;
            case CHECKING:
                bannerConnectionState = "NEGOCIATING";
                break;
            case CONNECTED:
            case COMPLETED:
                bannerConnectionState = "CONNECTED";
                break;
            case DISCONNECTED:
                bannerConnectionState = "DISCONNECTED";
                break;
            case FAILED:
                bannerConnectionState = "FAILED";
                break;
            case CLOSED:
                bannerConnectionState = "CLOSED";
                break;
            default:
                bannerConnectionState = state.name();
                break;
        }
        currentIceConnectionState = state;
        renderStatsBanner();
        updateManualStatsButtonState();
    }

    private void updateBannerStats(final Map<String, RTCStats> statsMap) {
        Long newestVideoBytes = null;
        double newestVideoTimestampUs = -1d;
        Double newestVideoJitterSeconds = null;
        Long videoWidth = null;
        Long videoHeight = null;
        Double videoFps = null;

        Long newestAudioBytes = null;
        double newestAudioTimestampUs = -1d;
        Double newestAudioJitterSeconds = null;

        String selectedLocalCandidateId = null;
        String selectedRemoteCandidateId = null;
        Double selectedRttSeconds = null;

        for (Map.Entry<String, RTCStats> entry : statsMap.entrySet()) {
            final RTCStats stats = entry.getValue();
            final Map<String, Object> members = stats.getMembers();
            final String statsType = stats.getType();

            if ("inbound-rtp".equals(statsType) || "outbound-rtp".equals(statsType)) {
                final String mediaType = getStringMember(members, "kind", getStringMember(members, "mediaType", ""));
                final Long bytes = getLongMember(members, "bytesReceived", getLongMember(members, "bytesSent", null));
                final Double jitterSeconds = getDoubleMember(members, "jitter", null);
                final double timestampUs = stats.getTimestampUs();

                if ("video".equalsIgnoreCase(mediaType)) {
                    final Long width = getLongMember(members, "frameWidth", null);
                    final Long height = getLongMember(members, "frameHeight", null);
                    final Double fps = getDoubleMember(members, "framesPerSecond", null);
                    if (width != null && width > 0) {
                        videoWidth = width;
                    }
                    if (height != null && height > 0) {
                        videoHeight = height;
                    }
                    if (fps != null && fps > 0d) {
                        videoFps = fps;
                    }
                    if (bytes != null && timestampUs > newestVideoTimestampUs) {
                        newestVideoTimestampUs = timestampUs;
                        newestVideoBytes = bytes;
                        newestVideoJitterSeconds = jitterSeconds;
                    }
                } else if ("audio".equalsIgnoreCase(mediaType)) {
                    if (bytes != null && timestampUs > newestAudioTimestampUs) {
                        newestAudioTimestampUs = timestampUs;
                        newestAudioBytes = bytes;
                        newestAudioJitterSeconds = jitterSeconds;
                    }
                }
            }

            if ("candidate-pair".equals(statsType)) {
                final String state = getStringMember(members, "state", "");
                if ("succeeded".equalsIgnoreCase(state) && selectedRttSeconds == null) {
                    selectedRttSeconds = getDoubleMember(members, "currentRoundTripTime", null);
                    selectedLocalCandidateId = getStringMember(members, "localCandidateId", null);
                    selectedRemoteCandidateId = getStringMember(members, "remoteCandidateId", null);
                }
            }

            if ("media-source".equalsIgnoreCase(statsType) || "track".equalsIgnoreCase(statsType)) {
                final String mediaType = getStringMember(members, "kind", getStringMember(members, "mediaType", "video"));
                if ("video".equalsIgnoreCase(mediaType)) {
                    final Long width = getLongMember(members, "width", getLongMember(members, "frameWidth", null));
                    final Long height = getLongMember(members, "height", getLongMember(members, "frameHeight", null));
                    final Double fps = getDoubleMember(members, "framesPerSecond", null);
                    if (width != null && width > 0) {
                        videoWidth = width;
                    }
                    if (height != null && height > 0) {
                        videoHeight = height;
                    }
                    if (fps != null && fps > 0d) {
                        videoFps = fps;
                    }
                }
            }
        }

        if (videoWidth != null && videoHeight != null) {
            bannerVideoResolution = videoWidth + "x" + videoHeight;
        }
        if (videoFps != null && videoFps > 0d) {
            bannerVideoFps = String.format(Locale.US, "%.2f", videoFps);
        }

        if (newestVideoBytes != null && newestVideoTimestampUs > 0d) {
            bannerVideoRateKbps = computeRateKbps(newestVideoBytes, newestVideoTimestampUs, lastVideoBytes, lastVideoTimestampUs);
            if (newestVideoJitterSeconds != null) {
                bannerVideoJitterMs = formatMs(newestVideoJitterSeconds * 1000d);
            }
            lastVideoBytes = newestVideoBytes;
            lastVideoTimestampUs = newestVideoTimestampUs;
        }

        if (newestAudioBytes != null && newestAudioTimestampUs > 0d) {
            bannerAudioRateKbps = computeRateKbps(newestAudioBytes, newestAudioTimestampUs, lastAudioBytes, lastAudioTimestampUs);
            if (newestAudioJitterSeconds != null) {
                bannerAudioJitterMs = formatMs(newestAudioJitterSeconds * 1000d);
            }
            lastAudioBytes = newestAudioBytes;
            lastAudioTimestampUs = newestAudioTimestampUs;
        }

        if (selectedRttSeconds != null) {
            bannerLatencyMs = formatMs(selectedRttSeconds * 1000d);
        }

        String localCandidateType = null;
        String remoteCandidateType = null;
        String localCandidateUrl = null;

        if (selectedLocalCandidateId != null && statsMap.containsKey(selectedLocalCandidateId)) {
            final RTCStats localCandidate = statsMap.get(selectedLocalCandidateId);
            if (localCandidate != null) {
                final Map<String, Object> localMembers = localCandidate.getMembers();
                bannerLocalAddress = getStringMember(localMembers, "ip",
                        getStringMember(localMembers, "address", bannerLocalAddress));
                localCandidateType = getStringMember(localMembers, "candidateType", null);
                localCandidateUrl = getStringMember(localMembers, "url", null);
            }
        }

        if (selectedRemoteCandidateId != null && statsMap.containsKey(selectedRemoteCandidateId)) {
            final RTCStats remoteCandidate = statsMap.get(selectedRemoteCandidateId);
            if (remoteCandidate != null) {
                final Map<String, Object> remoteMembers = remoteCandidate.getMembers();
                bannerRemoteAddress = getStringMember(remoteMembers, "ip",
                        getStringMember(remoteMembers, "address", bannerRemoteAddress));
                remoteCandidateType = getStringMember(remoteMembers, "candidateType", null);
            }
        }

        bannerPathType = classifyPathType(localCandidateType, remoteCandidateType, localCandidateUrl);

        renderStatsBanner();
    }

    private void renderStatsBanner() {
        final String bannerText = ""
				+ "\nMode: " + (master ? "MASTER" : "VIEWER")
			 	+ "\nState: " + bannerConnectionState
                + "\nRoute: " + bannerPathType
				+ "\n"
                + "\nLatency: " + bannerLatencyMs + " ms"
                + "\nVideo Rate: " + bannerVideoRateKbps + " kbps | Video Jitter: " + bannerVideoJitterMs + " ms"
                + "\nAudio Rate: " + bannerAudioRateKbps + " kbps | Audio Jitter: " + bannerAudioJitterMs + " ms"
                + "\nVideo: " + bannerVideoResolution + " @ " + bannerVideoFps + " FPS"
				+ "\n"
                + "\nLocal IP: " + bannerLocalAddress + " (This device)"
                + "\nRemote IP: " + bannerRemoteAddress + " (Peer device)";
				
        runOnUiThread(() -> {
            if (webrtcStatsText != null) {
                webrtcStatsText.setText(bannerText);
            }
        });
    }

    private String computeRateKbps(final long currentBytes, final double currentTimestampUs,
                                   final long previousBytes, final double previousTimestampUs) {
        if (previousBytes < 0 || previousTimestampUs <= 0d || currentTimestampUs <= previousTimestampUs) {
            return "--";
        }

        final double deltaSeconds = (currentTimestampUs - previousTimestampUs) / 1_000_000d;
        if (deltaSeconds <= 0d) {
            return "--";
        }

        final long deltaBytes = currentBytes - previousBytes;
        if (deltaBytes < 0L) {
            return "--";
        }

        final double rateKbps = (deltaBytes * 8d) / deltaSeconds / 1000d;
        return String.format(Locale.US, "%.0f", rateKbps);
    }

    private static final long MANUAL_STATS_DURATION_MS = TimeUnit.MINUTES.toMillis(120);

    private void startManualStatsCollection() {
        if (manualStatsCollecting) {
            return;
        }
        manualStatsCollecting = true;
        manualStatsJson = new JSONArray();
        manualStatsStartTimeMs = System.currentTimeMillis();
        manualLastVideoBytes = -1L;
        manualLastVideoTimestampUs = -1d;
        manualLastAudioBytes = -1L;
        manualLastAudioTimestampUs = -1d;
        manualLastLatencyMs = -1d;
        manualBasePacketsLost = -1L;
        manualBasePacketsReceived = -1L;
        manualBasePacketsSent = -1L;
        updateManualStatsButtonState();

        if (manualStatsFuture != null) {
            manualStatsFuture.cancel(true);
        }
        if (manualStatsStopFuture != null) {
            manualStatsStopFuture.cancel(true);
        }

        manualStatsFuture = manualStatsExecutor.scheduleAtFixedRate(() -> {
            if (!manualStatsCollecting || localPeer == null) {
                return;
            }
            final long elapsedMs = System.currentTimeMillis() - manualStatsStartTimeMs;
            final long elapsedSeconds = Math.max(0L, elapsedMs / 1000L);
            runOnUiThread(() -> {
                if (startStatsButton != null) {
                    startStatsButton.setText("Parar coleta (" + elapsedSeconds + " / " + (MANUAL_STATS_DURATION_MS / 1000L) + " s)");
                }
            });

            localPeer.getStats(rtcStatsReport -> {
                final Map<String, RTCStats> statsMap = rtcStatsReport.getStatsMap();
                final JSONObject sample = buildManualStatsSample(statsMap);
                if (sample != null) {
                    synchronized (WebRtcActivity.this) {
                        if (manualStatsJson != null) {
                            manualStatsJson.put(sample);
                        }
                    }
                }
            });
        }, 0, 100, TimeUnit.MILLISECONDS);

        manualStatsStopFuture = manualStatsExecutor.schedule(() -> {
            finishManualStatsCollection();
        }, MANUAL_STATS_DURATION_MS, TimeUnit.MILLISECONDS);
    }

    private void finishManualStatsCollection() {
        manualStatsCollecting = false;
        if (manualStatsFuture != null) {
            manualStatsFuture.cancel(true);
            manualStatsFuture = null;
        }
        if (manualStatsStopFuture != null) {
            manualStatsStopFuture.cancel(true);
            manualStatsStopFuture = null;
        }

        runOnUiThread(() -> {
            if (startStatsButton != null) {
                startStatsButton.setText("Iniciar coleta de estatísticas");
                startStatsButton.setEnabled(false);
            }
        });
        
        stopWebRtcTransmission();
        saveStatsJsonToDocuments();
    }

    private void stopWebRtcTransmission() {
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Log.e(TAG, "Failed to stop webrtc video capture. ", e);
            }
        }

        if (client != null) {
            client.disconnect();
        }
    }

    private void saveStatsJsonToDocuments() {
        if (manualStatsJson == null) {
            runOnUiThread(() -> Toast.makeText(this, "Nenhum dado de análise disponível para salvar.", Toast.LENGTH_LONG).show());
            updateManualStatsButtonState();
            return;
        }

        final String suggestedName = "webrtc_stats_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date())
                + ".json";

        runOnUiThread(() -> {
            final EditText nameInput = new EditText(this);
            nameInput.setText(suggestedName);
            nameInput.setSelection(suggestedName.length());

            new AlertDialog.Builder(this)
                    .setTitle("Nome do arquivo")
                    .setMessage("Confirme ou edite o nome do arquivo JSON:")
                    .setView(nameInput)
                    .setNegativeButton("Cancelar", (dialog, which) -> updateManualStatsButtonState())
                    .setPositiveButton("Salvar", (dialog, which) -> saveStatsJsonWithName(nameInput.getText().toString()))
                    .show();
        });
    }

    private void saveStatsJsonWithName(final String requestedName) {
        if (manualStatsJson == null) {
            runOnUiThread(() -> Toast.makeText(this, "Nenhum dado de análise disponível para salvar.", Toast.LENGTH_LONG).show());
            updateManualStatsButtonState();
            return;
        }

        final String fileName = sanitizeStatsJsonFileName(requestedName);
        final String savedPath = "Downloads/" + fileName;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            final ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);

            final Uri itemUri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);

            if (itemUri == null) {
                runOnUiThread(() -> Toast.makeText(this, "Não foi possível criar o arquivo em Downloads.", Toast.LENGTH_LONG).show());
                updateManualStatsButtonState();
                return;
            }

            try (OutputStream outputStream = getContentResolver().openOutputStream(itemUri)) {
                if (outputStream == null) {
                    throw new IOException("Não foi possível abrir o arquivo para escrita.");
                }
                outputStream.write(manualStatsJson.toString(2).getBytes(Charset.forName("UTF-8")));
                outputStream.flush();
                values.clear();
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(itemUri, values, null, null);
                runOnUiThread(() -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Arquivo salvo")
                            .setMessage("Arquivo salvo em: " + savedPath)
                            .setPositiveButton("OK", (dialog, which) -> finish())
                            .show();
                });
                return;
            } catch (IOException | JSONException ex) {
                Log.e(TAG, "Erro ao salvar arquivo de análise", ex);
                runOnUiThread(() -> Toast.makeText(this, "Erro ao salvar arquivo: " + ex.getMessage(), Toast.LENGTH_LONG).show());
                updateManualStatsButtonState();
                return;
            }
        }

        final File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (downloadsDir == null) {
            runOnUiThread(() -> Toast.makeText(this, "Não foi possível acessar a pasta Downloads.", Toast.LENGTH_LONG).show());
            updateManualStatsButtonState();
            return;
        }

        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
            runOnUiThread(() -> Toast.makeText(this, "Não foi possível criar a pasta Downloads.", Toast.LENGTH_LONG).show());
            updateManualStatsButtonState();
            return;
        }

        final File outputFile = new File(downloadsDir, fileName);
        try (FileOutputStream outputStream = new FileOutputStream(outputFile)) {
            outputStream.write(manualStatsJson.toString(2).getBytes(Charset.forName("UTF-8")));
            outputStream.flush();
            runOnUiThread(() -> {
                new AlertDialog.Builder(this)
                        .setTitle("Arquivo salvo")
                        .setMessage("Arquivo salvo em: " + outputFile.getAbsolutePath())
                        .setPositiveButton("OK", (dialog, which) -> finish())
                        .show();
            });
            return;
        } catch (IOException | JSONException ex) {
            Log.e(TAG, "Erro ao salvar arquivo de análise", ex);
            runOnUiThread(() -> Toast.makeText(this, "Erro ao salvar arquivo: " + ex.getMessage(), Toast.LENGTH_LONG).show());
        } finally {
            updateManualStatsButtonState();
        }
    }

    private void saveStatsJsonToUri(final Uri uri) {
        if (uri == null || manualStatsJson == null) {
            runOnUiThread(() -> Toast.makeText(this, "Nenhum dado de análise disponível para salvar.", Toast.LENGTH_LONG).show());
            updateManualStatsButtonState();
            return;
        }

        try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
            if (outputStream == null) {
                throw new IOException("Não foi possível abrir o arquivo para escrita.");
            }
            outputStream.write(manualStatsJson.toString(2).getBytes(Charset.forName("UTF-8")));
            outputStream.flush();
            runOnUiThread(() -> {
                Toast.makeText(this, "Análise salva com sucesso.", Toast.LENGTH_LONG).show();
                finish();
            });
            return;
        } catch (IOException | JSONException ex) {
            Log.e(TAG, "Erro ao salvar arquivo de análise", ex);
            runOnUiThread(() -> Toast.makeText(this, "Erro ao salvar arquivo: " + ex.getMessage(), Toast.LENGTH_LONG).show());
        } finally {
            updateManualStatsButtonState();
        }
    }

    private JSONObject buildManualStatsSample(final Map<String, RTCStats> statsMap) {
        if (statsMap == null) {
            return null;
        }

        double latencyMs = -1d;
        double jitterMs = -1d;
        double jitterAudioMs = -1d;
        double jitterVideoMs = -1d;
        long totalPacketsLost = 0L;
        long totalPacketsReceived = 0L;
        long totalPacketsSent = 0L;
        long currentVideoBytes = -1L;
        double currentVideoTimestampUs = -1d;
        long currentAudioBytes = -1L;
        double currentAudioTimestampUs = -1d;
        Long videoWidth = null;
        Long videoHeight = null;
        Double videoFps = null;

        for (Map.Entry<String, RTCStats> entry : statsMap.entrySet()) {
            final RTCStats stats = entry.getValue();
            final Map<String, Object> members = stats.getMembers();
            final String statsType = stats.getType();

            if ("candidate-pair".equals(statsType)) {
                final String state = getStringMember(members, "state", "");
                if ("succeeded".equalsIgnoreCase(state) && latencyMs < 0d) {
                    final Double rttSeconds = getDoubleMember(members, "currentRoundTripTime", null);
                    if (rttSeconds != null) {
                        latencyMs = rttSeconds * 1000d;
                    }
                }
            }

            if ("inbound-rtp".equals(statsType) || "outbound-rtp".equals(statsType)) {
                final String mediaType = getStringMember(members, "kind", getStringMember(members, "mediaType", ""));
                final Long bytes = getLongMember(members, "bytesReceived", getLongMember(members, "bytesSent", null));
                final Double jitterSeconds = getDoubleMember(members, "jitter", null);
                final Long lost = getLongMember(members, "packetsLost", 0L);
                final Long received = getLongMember(members, "packetsReceived", 0L);
                final Long sent = getLongMember(members, "packetsSent", 0L);
                final double timestampUs = stats.getTimestampUs();

                if ("video".equalsIgnoreCase(mediaType)) {
                    if (bytes != null && timestampUs > currentVideoTimestampUs) {
                        currentVideoTimestampUs = timestampUs;
                        currentVideoBytes = bytes;
                    }
                    final Long width = getLongMember(members, "frameWidth", null);
                    final Long height = getLongMember(members, "frameHeight", null);
                    final Double fps = getDoubleMember(members, "framesPerSecond", null);
                    if (width != null && width > 0) {
                        videoWidth = width;
                    }
                    if (height != null && height > 0) {
                        videoHeight = height;
                    }
                    if (fps != null && fps > 0d) {
                        videoFps = fps;
                    }
                    if (jitterSeconds != null && jitterSeconds >= 0d) {
                        jitterVideoMs = jitterSeconds * 1000d;
                    }
                } else if ("audio".equalsIgnoreCase(mediaType)) {
                    if (bytes != null && timestampUs > currentAudioTimestampUs) {
                        currentAudioTimestampUs = timestampUs;
                        currentAudioBytes = bytes;
                    }
                }

                if (jitterMs < 0d && jitterSeconds != null && jitterSeconds >= 0d) {
                    jitterMs = jitterSeconds * 1000d;
                }

                totalPacketsLost += lost;
                totalPacketsReceived += received;
                totalPacketsSent += sent;
            }

            if ("candidate-pair".equals(statsType)) {
                final String state = getStringMember(members, "state", "");
                if ("succeeded".equalsIgnoreCase(state) && latencyMs < 0d) {
                    final Double rttSeconds = getDoubleMember(members, "currentRoundTripTime", null);
                    if (rttSeconds != null) {
                        latencyMs = rttSeconds * 1000d;
                    }
                }
            }

            if ("media-source".equalsIgnoreCase(statsType) || "track".equalsIgnoreCase(statsType)) {
                final String mediaType = getStringMember(members, "kind", getStringMember(members, "mediaType", "video"));
                if ("video".equalsIgnoreCase(mediaType)) {
                    final Long width = getLongMember(members, "width", getLongMember(members, "frameWidth", null));
                    final Long height = getLongMember(members, "height", getLongMember(members, "frameHeight", null));
                    final Double fps = getDoubleMember(members, "framesPerSecond", null);
                    if (width != null && width > 0) {
                        videoWidth = width;
                    }
                    if (height != null && height > 0) {
                        videoHeight = height;
                    }
                    if (fps != null && fps > 0d) {
                        videoFps = fps;
                    }
                }
            }
        }

        if (manualBasePacketsLost < 0L) {
            manualBasePacketsLost = totalPacketsLost;
        }
        if (manualBasePacketsReceived < 0L) {
            manualBasePacketsReceived = totalPacketsReceived;
        }
        if (manualBasePacketsSent < 0L) {
            manualBasePacketsSent = totalPacketsSent;
        }

        if (latencyMs >= 0d) {
            manualLastLatencyMs = latencyMs;
        }

        final long packetsLost = Math.max(0L, totalPacketsLost - manualBasePacketsLost);
        final long packetsReceived = Math.max(0L, totalPacketsReceived - manualBasePacketsReceived);
        final long packetsSent = Math.max(0L, totalPacketsSent - manualBasePacketsSent);

        final double bitrateVideoKbps = (currentVideoBytes >= 0 && manualLastVideoTimestampUs > 0d && currentVideoTimestampUs > manualLastVideoTimestampUs)
                ? (currentVideoBytes - manualLastVideoBytes) * 8d / ((currentVideoTimestampUs - manualLastVideoTimestampUs) / 1_000_000d) / 1000d
                : -1d;
        final double bitrateAudioKbps = (currentAudioBytes >= 0 && manualLastAudioTimestampUs > 0d && currentAudioTimestampUs > manualLastAudioTimestampUs)
                ? (currentAudioBytes - manualLastAudioBytes) * 8d / ((currentAudioTimestampUs - manualLastAudioTimestampUs) / 1_000_000d) / 1000d
                : -1d;

        if (currentVideoBytes >= 0) {
            manualLastVideoBytes = currentVideoBytes;
            manualLastVideoTimestampUs = currentVideoTimestampUs;
        }
        if (currentAudioBytes >= 0) {
            manualLastAudioBytes = currentAudioBytes;
            manualLastAudioTimestampUs = currentAudioTimestampUs;
        }

        final JSONObject sample = new JSONObject();
        try {
            sample.put("timestampMs", System.currentTimeMillis());
            sample.put("latencyMs", latencyMs >= 0d ? latencyMs : manualLastLatencyMs >= 0d ? manualLastLatencyMs : 0d);
            sample.put("jitterMs", jitterMs >= 0d ? jitterMs : JSONObject.NULL);
            sample.put("jitterAudioMs", jitterAudioMs >= 0d ? jitterAudioMs : JSONObject.NULL);
            sample.put("jitterVideoMs", jitterVideoMs >= 0d ? jitterVideoMs : JSONObject.NULL);
            sample.put("bitrateKbps", bitrateVideoKbps >= 0d ? String.format(Locale.US, "%.2f", bitrateVideoKbps) : bitrateAudioKbps >= 0d ? String.format(Locale.US, "%.2f", bitrateAudioKbps) : JSONObject.NULL);
            sample.put("bitrateAudioKbps", bitrateAudioKbps >= 0d ? String.format(Locale.US, "%.2f", bitrateAudioKbps) : JSONObject.NULL);
            sample.put("bitrateVideoKbps", bitrateVideoKbps >= 0d ? String.format(Locale.US, "%.2f", bitrateVideoKbps) : JSONObject.NULL);
            final long resolvedVideoWidth = videoWidth != null ? videoWidth : (long) VIDEO_SIZE_WIDTH;
            final long resolvedVideoHeight = videoHeight != null ? videoHeight : (long) VIDEO_SIZE_HEIGHT;
            final double resolvedVideoFps = videoFps != null ? videoFps : (double) VIDEO_FPS;
            sample.put("videoWidth", resolvedVideoWidth);
            sample.put("videoHeight", resolvedVideoHeight);
            sample.put("videoFps", resolvedVideoFps);
            sample.put("packetsLost", packetsLost);
            sample.put("packetsReceived", packetsReceived);
            sample.put("packetsSent", packetsSent);
        } catch (JSONException ex) {
            Log.e(TAG, "Erro ao construir amostra de métricas", ex);
            return null;
        }

        return sample;
    }

    private void updateManualStatsButtonState() {
        runOnUiThread(() -> {
            if (startStatsButton == null) {
                return;
            }
            if (manualStatsCollecting) {
                startStatsButton.setVisibility(View.VISIBLE);
                startStatsButton.setEnabled(true);
                startStatsButton.setText("Parar coleta");
                return;
            }

            if (currentIceConnectionState == PeerConnection.IceConnectionState.CONNECTED || currentIceConnectionState == PeerConnection.IceConnectionState.COMPLETED) {
                startStatsButton.setVisibility(View.VISIBLE);
                startStatsButton.setEnabled(true);
                startStatsButton.setText("Iniciar coleta de estatísticas");
            } else {
                startStatsButton.setVisibility(View.GONE);
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                saveStatsJsonToUri(data.getData());
            } else {
                runOnUiThread(() -> Toast.makeText(this, "Salvamento cancelado.", Toast.LENGTH_SHORT).show());
                updateManualStatsButtonState();
            }
        }
    }

    private String formatMs(final double valueInMs) {
        if (Double.isNaN(valueInMs) || Double.isInfinite(valueInMs) || valueInMs < 0d) {
            return "--";
        }
        return String.format(Locale.US, "%.0f", valueInMs);
    }

    private String getStringMember(final Map<String, Object> members, final String key, final String fallbackValue) {
        final Object value = members.get(key);
        if (value == null) {
            return fallbackValue;
        }
        return String.valueOf(value);
    }

    private Long getLongMember(final Map<String, Object> members, final String key, final Long fallbackValue) {
        final Object value = members.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return fallbackValue;
    }

    private Double getDoubleMember(final Map<String, Object> members, final String key, final Double fallbackValue) {
        final Object value = members.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return fallbackValue;
    }

    private String classifyPathType(final String localCandidateType,
                                    final String remoteCandidateType,
                                    final String localCandidateUrl) {
        final boolean relayInUse = "relay".equalsIgnoreCase(safeString(localCandidateType))
                || "relay".equalsIgnoreCase(safeString(remoteCandidateType));

        if (relayInUse) {
            final String url = safeString(localCandidateUrl).toLowerCase(Locale.US);
            if (url.contains("amazonaws.com") || url.contains("api.aws") || url.contains("kinesisvideo")) {
                return "VIA TURN AWS";
            }
            return "VIA TURN";
        }

        final boolean isDirect = isDirectCandidateType(localCandidateType) || isDirectCandidateType(remoteCandidateType);
        if (isDirect) {
            return "REAL P2P";
        }

        return "UNDEFINED";
    }

    private boolean isDirectCandidateType(final String candidateType) {
        final String normalized = safeString(candidateType).toLowerCase(Locale.US);
        return "host".equals(normalized) || "srflx".equals(normalized) || "prflx".equals(normalized);
    }

    private String safeString(final String value) {
        return value == null ? "" : value;
    }

    private Message createIceCandidateMessage(final IceCandidate iceCandidate) {
        final String sdpMid = iceCandidate.sdpMid;
        final int sdpMLineIndex = iceCandidate.sdpMLineIndex;
        final String sdp = iceCandidate.sdp;

        final String messagePayload =
                "{\"candidate\":\""
                        + sdp
                        + "\",\"sdpMid\":\""
                        + sdpMid
                        + "\",\"sdpMLineIndex\":"
                        + sdpMLineIndex
                        + "}";

        final String senderClientId = (master) ? "" : mClientId;

        return new Message("ICE_CANDIDATE", recipientClientId, senderClientId,
                new String(Base64.encode(messagePayload.getBytes(),
                        Base64.URL_SAFE | Base64.NO_WRAP)));
    }

    private void addStreamToLocalPeer() {

        final MediaStream stream = peerConnectionFactory.createLocalMediaStream(LOCAL_MEDIA_STREAM_LABEL);

        // Only add local media for masters that are allowed to transmit
        if (master && localVideoTrack != null) {
            if (!stream.addTrack(localVideoTrack)) {
                Log.e(TAG, "Add video track failed");
            }
            localPeer.addTrack(stream.videoTracks.get(0), Collections.singletonList(stream.getId()));
        }

        if (master && isAudioSent && localAudioTrack != null) {
            if (!stream.addTrack(localAudioTrack)) {
                Log.e(TAG, "Add audio track failed");
            }

            if (!stream.audioTracks.isEmpty()) {
                localPeer.addTrack(stream.audioTracks.get(0), Collections.singletonList(stream.getId()));
                Log.d(TAG, "Sending audio track");
            }
        }

    }

    private void addDataChannelToLocalPeer() {
        Log.d(TAG, "Data channel addDataChannelToLocalPeer");
        final DataChannel localDataChannel = localPeer.createDataChannel("data-channel-of-" + mClientId, new DataChannel.Init());
        localDataChannel.registerObserver(new DataChannel.Observer() {
            @Override
            public void onBufferedAmountChange(long l) {
                Log.d(TAG, "Local Data Channel onBufferedAmountChange called with amount " + l);
            }

            @Override
            public void onStateChange() {
                Log.d(TAG, "Local Data Channel onStateChange: state: " + localDataChannel.state().toString());

                if (sendDataChannelButton != null) {
                    runOnUiThread(() -> {
                        sendDataChannelButton.setEnabled(localDataChannel.state() == DataChannel.State.OPEN);
                    });
                }
            }

            @Override
            public void onMessage(final DataChannel.Buffer buffer) {
                // Send out data, no op on sender side
            }
        });

        sendDataChannelButton.setOnClickListener(view -> {
            localDataChannel.send(new DataChannel.Buffer(
                    ByteBuffer.wrap(dataChannelText.getText().toString()
                            .getBytes(Charset.defaultCharset())), false));
            dataChannelText.setText("");
        });
    }

    // when mobile sdk is viewer (direct connection only)
    private void createSdpOffer() {
        MediaConstraints sdpMediaConstraints = new MediaConstraints();

        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));

        if (localPeer == null) {
            createLocalPeerConnection();
        }

        localPeer.createOffer(new KinesisVideoSdpObserver() {

            @Override
            public void onCreateSuccess(SessionDescription sessionDescription) {
                super.onCreateSuccess(sessionDescription);

                localPeer.setLocalDescription(new KinesisVideoSdpObserver(), sessionDescription);

                final Message sdpOfferMessage = Message.createOfferMessage(sessionDescription, mClientId);

                if (isValidClient()) {
                    client.sendSdpOffer(sdpOfferMessage);
                } else {
                    notifySignalingConnectionFailed();
                }
            }

        }, sdpMediaConstraints);
    }


    // when local is set to be the master or storage session viewer
    private void createSdpAnswer() {
        final MediaConstraints sdpMediaConstraints = new MediaConstraints();

        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
        sdpMediaConstraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));

        localPeer.createAnswer(new KinesisVideoSdpObserver() {

            @Override
            public void onCreateSuccess(final SessionDescription sessionDescription) {
                Log.d(TAG, "Creating answer: success");
                super.onCreateSuccess(sessionDescription);
                
                localPeer.setLocalDescription(new KinesisVideoSdpObserver(), sessionDescription);
                
                final Message answer = Message.createAnswerMessage(sessionDescription, master, recipientClientId);
                client.sendSdpAnswer(answer);

                peerConnectionFoundMap.put(recipientClientId, localPeer);
                handlePendingIceCandidates(recipientClientId);
            }

            @Override
            public void onCreateFailure(final String error) {
                super.onCreateFailure(error);
                // Device is unable to support the requested media format
                if (error.contains("ERROR_CONTENT")) {
                    Log.e(TAG, "No supported codec is present in the offer!");
                }
                gotException = true;
            }
        }, sdpMediaConstraints);
    }

    private void addRemoteStreamToVideoView(MediaStream stream) {

        final VideoTrack remoteVideoTrack = stream.videoTracks != null && !stream.videoTracks.isEmpty() ? stream.videoTracks.get(0) : null;

        AudioTrack remoteAudioTrack = stream.audioTracks != null && !stream.audioTracks.isEmpty() ? stream.audioTracks.get(0) : null;

        if (remoteAudioTrack != null) {
            remoteAudioTrack.setEnabled(true);
            Log.d(TAG, "remoteAudioTrack received: State=" + remoteAudioTrack.state().name());
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioManager.setSpeakerphoneOn(true);
        }

        if (remoteVideoTrack != null) {
            runOnUiThread(() -> {
                try {
                    Log.d(TAG, "remoteVideoTrackId=" + remoteVideoTrack.id() + " videoTrackState=" + remoteVideoTrack.state());
                    resizeLocalView();
                    remoteVideoTrack.addSink(remoteView);
                    resizeRemoteView();
                } catch (Exception e) {
                    Log.e(TAG, "Error in setting remote video view" + e);
                }
            });
        } else {
            Log.e(TAG, "Error in setting remote track");
        }

    }

    /**
     * Constructs and returns signed URL for the specified endpoint.
     *
     * @param endpoint The websocket endpoint (master or viewer endpoint)
     * @return A signed URL. {@code null} if there was an issue fetching credentials.
     */
    private URI getSignedUri(final String endpoint) {
        final String accessKey = mCreds.getAWSAccessKeyId();
        final String secretKey = mCreds.getAWSSecretKey();
        final String sessionToken = Optional.of(mCreds)
                .filter(creds -> creds instanceof AWSSessionCredentials)
                .map(awsCredentials -> (AWSSessionCredentials) awsCredentials)
                .map(AWSSessionCredentials::getSessionToken)
                .orElse("");

        if (accessKey.isEmpty() || secretKey.isEmpty()) {
            Toast.makeText(this, "Failed to fetch credentials!", Toast.LENGTH_LONG).show();
            return null;
        }

        return AwsV4Signer.sign(
                URI.create(endpoint),
                accessKey,
                secretKey,
                sessionToken,
                URI.create(mWssEndpoint),
                mRegion,
                new Date().getTime());
    }

    @SuppressLint("ClickableViewAccessibility")
    private void resizeLocalView() {
        final DisplayMetrics displayMetrics = new DisplayMetrics();
        final ViewGroup.LayoutParams lp = localView.getLayoutParams();
        getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
        lp.height = (int) (displayMetrics.heightPixels * 0.25);
        lp.width = (int) (displayMetrics.widthPixels * 0.25);
        localView.setLayoutParams(lp);
        localView.setOnTouchListener(new View.OnTouchListener() {
            private final int mMarginRight = displayMetrics.widthPixels;
            private final int mMarginBottom = displayMetrics.heightPixels;
            private int deltaOfDownXAndMargin, deltaOfDownYAndMargin;

            @Override
            public boolean onTouch(View view, MotionEvent motionEvent) {
                final int X = (int) motionEvent.getRawX();
                final int Y = (int) motionEvent.getRawY();
                switch (motionEvent.getAction() & MotionEvent.ACTION_MASK) {
                    case MotionEvent.ACTION_DOWN:
                        FrameLayout.LayoutParams lParams = (FrameLayout.LayoutParams) lp;

                        deltaOfDownXAndMargin = X + lParams.rightMargin;
                        deltaOfDownYAndMargin = Y + lParams.bottomMargin;

                        return true;
                    case MotionEvent.ACTION_MOVE:
                        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) lp;

                        layoutParams.rightMargin = deltaOfDownXAndMargin - X;
                        layoutParams.bottomMargin = deltaOfDownYAndMargin - Y;

                       
                        // shouldn't be out of screen
                        if (layoutParams.rightMargin >= mMarginRight - lp.width) {
                            layoutParams.rightMargin = mMarginRight - lp.width;
                                               }

                        if (layoutParams.bottomMargin >= mMarginBottom - lp.height) {
                            layoutParams.bottomMargin = mMarginBottom - lp.height;
                        }

                        if (layoutParams.rightMargin <= 0) {
                            layoutParams.rightMargin = 0;
                        }

                        if (layoutParams.bottomMargin <=  0) {
                            layoutParams.bottomMargin = 0;
                        }

                        localView.setLayoutParams(layoutParams);
                        break;
                }
                return false;
            }
        });
    }

    private void resizeRemoteView() {
        final DisplayMetrics displayMetrics = new DisplayMetrics();
        final ViewGroup.LayoutParams lp = remoteView.getLayoutParams();
        getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
        lp.height = (int) (displayMetrics.heightPixels * 0.75);
        lp.width = (int) (displayMetrics.widthPixels * 0.75);
        remoteView.setLayoutParams(lp);
        localView.bringToFront();
    }

    private void createNotificationChannel() {
        // Create the NotificationChannel, but only on API 26+ because
        // the NotificationChannel class is new and not in the support library
        final CharSequence name = getString(R.string.data_channel_notification);
        final String description = getString(R.string.data_channel_notification_description);
        final int importance = NotificationManager.IMPORTANCE_HIGH;
        final NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
        channel.setDescription(description);
        // Register the channel with the system; you can't change the importance
        // or other notification behaviors after this
        final NotificationManager notificationManager = getSystemService(NotificationManager.class);
        notificationManager.createNotificationChannel(channel);
    }

    private String sanitizeStatsJsonFileName(final String requestedName) {
        String fileName = requestedName == null ? "" : requestedName.trim();
        if (fileName.isEmpty()) {
            fileName = "webrtc_stats_"
                    + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        }

        fileName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!fileName.toLowerCase(Locale.US).endsWith(".json")) {
            fileName += ".json";
        }
        return fileName;
    }
}
