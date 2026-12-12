package de.rccars.flitzer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.net.wifi.p2p.WifiP2pGroup;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;

import de.rccars.flitzer.core.Platform;

import java.util.ArrayList;

/** Android side of the multiplayer: Wi-Fi locks, the text input dialog and the Wi-Fi Direct network. */
final class AndroidNet {
    static final int PERMISSION_REQUEST = 47;
    private static final String NEARBY = "android.permission.NEARBY_WIFI_DEVICES";

    private final Activity activity;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WifiManager.MulticastLock multicast;
    private WifiManager.WifiLock wifiLock;
    private WifiP2pManager p2p;
    private WifiP2pManager.Channel channel;
    private Platform.WifiReply pending;
    private Runnable afterDialog;

    AndroidNet(Activity activity, Runnable afterDialog) {
        this.activity = activity;
        this.afterDialog = afterDialog;
    }

    // ------------------------------------------------------------------ Wi-Fi locks

    @SuppressWarnings("deprecation")
    synchronized void lock(boolean on) {
        try {
            WifiManager wm = (WifiManager) activity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return;
            if (on) {
                if (multicast == null) {
                    multicast = wm.createMulticastLock("rcflitzer");
                    multicast.setReferenceCounted(false);
                }
                if (!multicast.isHeld()) multicast.acquire();
                if (wifiLock == null) {
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "rcflitzer");
                    wifiLock.setReferenceCounted(false);
                }
                if (!wifiLock.isHeld()) wifiLock.acquire();
            } else {
                if (multicast != null && multicast.isHeld()) multicast.release();
                if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
            }
        } catch (RuntimeException ignored) {
            // without the locks the game still runs, the search may only be slower
        }
    }

    // ------------------------------------------------------------------ text input

    void askText(final String title, final String hint, final String initial, final Platform.TextReply reply) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                final EditText edit = new EditText(activity);
                edit.setSingleLine(true);
                // the game checks every answer itself; this only keeps the field short
                edit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
                edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                edit.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
                if (hint != null) edit.setHint(hint);
                if (initial != null) {
                    edit.setText(initial);
                    edit.setSelection(initial.length());
                }
                FrameLayout box = new FrameLayout(activity);
                int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
                box.setPadding(pad, pad / 2, pad, 0);
                box.addView(edit);
                final boolean[] answered = {false};
                AlertDialog d = new AlertDialog.Builder(activity)
                        .setTitle(title)
                        .setView(box)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                answered[0] = true;
                                reply.text(edit.getText().toString());
                            }
                        })
                        .setNegativeButton("Abbrechen", null)
                        .create();
                d.setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        if (!answered[0]) reply.text(null);
                        if (afterDialog != null) afterDialog.run();
                    }
                });
                try {
                    d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
                } catch (RuntimeException ignored) {
                    // the keyboard comes when the field is tapped
                }
                d.show();
                edit.requestFocus();
            }
        });
    }

    // ------------------------------------------------------------------ Wi-Fi Direct

    void wifiDirect(final boolean on, final Platform.WifiReply reply) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!on) {
                    stopGroup();
                    return;
                }
                String[] missing = missingPermissions();
                if (missing.length > 0) {
                    pending = reply;
                    activity.requestPermissions(missing, PERMISSION_REQUEST);
                    return;
                }
                startGroup(reply);
            }
        });
    }

    /** From the activity: the player answered the permission question. */
    void permissionsAnswered() {
        Platform.WifiReply r = pending;
        pending = null;
        if (r == null) return;
        if (missingPermissions().length > 0) {
            r.group(null, null, "Ohne die Erlaubnis für Geräte in der Nähe kann das Handy kein Wi-Fi-Direct-Netz aufspannen.");
        } else {
            startGroup(r);
        }
    }

    private String[] missingPermissions() {
        ArrayList<String> need = new ArrayList<String>();
        if (Build.VERSION.SDK_INT >= 23) {
            if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(NEARBY) != PackageManager.PERMISSION_GRANTED) {
                need.add(NEARBY);
            }
            if (activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                need.add(Manifest.permission.ACCESS_FINE_LOCATION);
                need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
        }
        return need.toArray(new String[0]);
    }

    private void startGroup(final Platform.WifiReply reply) {
        try {
            if (p2p == null) p2p = (WifiP2pManager) activity.getSystemService(Context.WIFI_P2P_SERVICE);
            if (p2p == null) {
                reply.group(null, null, "Dieses Handy kann kein Wi-Fi Direct.");
                return;
            }
            if (channel == null) channel = p2p.initialize(activity, Looper.getMainLooper(), null);
            // an old group of this app would block a new one
            p2p.removeGroup(channel, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    createGroup(reply);
                }

                @Override
                public void onFailure(int reason) {
                    createGroup(reply);
                }
            });
        } catch (RuntimeException e) {
            reply.group(null, null, "Wi-Fi Direct geht nicht: " + e.getMessage());
        }
    }

    private void createGroup(final Platform.WifiReply reply) {
        try {
            p2p.createGroup(channel, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    askGroup(reply, 0);
                }

                @Override
                public void onFailure(int reason) {
                    String why;
                    if (reason == WifiP2pManager.P2P_UNSUPPORTED) why = "Dieses Handy unterstützt kein Wi-Fi Direct.";
                    else if (reason == WifiP2pManager.BUSY) why = "Wi-Fi Direct ist gerade belegt. WLAN kurz aus- und wieder einschalten.";
                    else why = "Das Netz ließ sich nicht aufspannen. Ist das WLAN eingeschaltet?";
                    reply.group(null, null, why);
                }
            });
        } catch (RuntimeException e) {
            reply.group(null, null, "Wi-Fi Direct geht nicht: " + e.getMessage());
        }
    }

    /** The group needs a moment until its name and password exist. */
    private void askGroup(final Platform.WifiReply reply, final int tries) {
        try {
            p2p.requestGroupInfo(channel, new WifiP2pManager.GroupInfoListener() {
                @Override
                public void onGroupInfoAvailable(WifiP2pGroup g) {
                    if (g != null && g.getNetworkName() != null && g.getPassphrase() != null) {
                        reply.group(g.getNetworkName(), g.getPassphrase(), null);
                    } else if (tries < 12) {
                        ui.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                askGroup(reply, tries + 1);
                            }
                        }, 500);
                    } else {
                        reply.group(null, null, "Das Netz meldet keinen Namen. Bitte noch einmal versuchen.");
                    }
                }
            });
        } catch (RuntimeException e) {
            reply.group(null, null, "Wi-Fi Direct geht nicht: " + e.getMessage());
        }
    }

    private void stopGroup() {
        try {
            if (p2p != null && channel != null) p2p.removeGroup(channel, null);
        } catch (RuntimeException ignored) {
            // already gone
        }
    }

    void destroy() {
        lock(false);
        stopGroup();
    }
}
