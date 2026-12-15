package app.hisn.android;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.hisn.core.MacLock;

/**
 * "Locked by your Mac": shows the request code and takes the Mac's answer.
 *
 * <p>Built from plain views with no app state beyond {@link MacLockStore}, so it still opens
 * when the rest of the app cannot start. A right answer removes the Mac's secret, loosens the
 * managed switches and gives up device ownership; Unlure can then be turned off as usual.</p>
 */
public final class MacUnlockActivity extends Activity {
    private TextView message;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        int pad = dp(24);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad * 2, pad, pad);

        column.addView(text(getString(R.string.mac_lock_title), 26, true));
        if (MacLockStore.answered(this)) {
            // A right answer was given, but Android did not let go last time: finish now.
            message = text("", 15, false);
            Button finish = new Button(this);
            finish.setText(R.string.mac_lock_unlock);
            finish.setOnClickListener(v -> release());
            column.addView(finish);
            column.addView(message);
            setContentView(wrap(column));
            release();
            return;
        }
        if (!MacLockStore.paired(this)) {
            column.addView(text(getString(R.string.mac_lock_none), 16, false));
            setContentView(wrap(column));
            return;
        }
        column.addView(text(getString(R.string.mac_lock_body), 16, false));
        column.addView(text(getString(R.string.mac_lock_paired, MacLockStore.macName(this),
                MacLockStore.fingerprint(this)), 13, false));

        column.addView(text(getString(R.string.mac_lock_step_request), 16, false));
        TextView request = text(MacLock.group(MacLockStore.request(this)), 34, true);
        request.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        request.setGravity(Gravity.CENTER);
        request.setTextIsSelectable(true);
        request.setContentDescription(MacLockStore.request(this));
        column.addView(request);

        column.addView(text(getString(R.string.mac_lock_step_answer), 16, false));
        EditText answer = new EditText(this);
        answer.setHint(R.string.mac_lock_answer_hint);
        answer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        answer.setTypeface(Typeface.MONOSPACE);
        answer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        column.addView(answer);

        Button unlock = new Button(this);
        unlock.setText(R.string.mac_lock_unlock);
        unlock.setOnClickListener(v -> unlock(answer.getText().toString()));
        column.addView(unlock);

        message = text("", 15, false);
        column.addView(message);

        // Lost Mac: the recovery code starts the same wait, counted on this phone.
        column.addView(text(getString(R.string.mac_lock_lost_title), 20, true));
        recoveryStatus = text("", 15, false);
        column.addView(recoveryStatus);
        recoveryBody = text(getString(R.string.mac_lock_lost_body), 14, false);
        column.addView(recoveryBody);
        recoveryCode = new EditText(this);
        recoveryCode.setHint(R.string.mac_lock_recovery_hint);
        recoveryCode.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        recoveryCode.setTypeface(Typeface.MONOSPACE);
        column.addView(recoveryCode);
        recoveryButton = new Button(this);
        recoveryButton.setOnClickListener(v -> onRecoveryButton());
        column.addView(recoveryButton);
        recoveryStop = new Button(this);
        recoveryStop.setText(R.string.mac_lock_recovery_stop);
        recoveryStop.setOnClickListener(v -> { MacLockStore.stopRecovery(this); showRecovery(); });
        column.addView(recoveryStop);
        showRecovery();
        setContentView(wrap(column));
    }

    private TextView recoveryStatus;
    private TextView recoveryBody;
    private EditText recoveryCode;
    private Button recoveryButton;
    private Button recoveryStop;

    @Override
    protected void onResume() {
        super.onResume();
        // The wait may have ended while the page sat in the background.
        if (recoveryButton != null && MacLockStore.paired(this)) showRecovery();
    }

    private void showRecovery() {
        long left = MacLockStore.recoveryMillisLeft(this);
        boolean running = left != MacLockStore.NO_RECOVERY;
        recoveryBody.setVisibility(running ? android.view.View.GONE : android.view.View.VISIBLE);
        recoveryCode.setVisibility(running ? android.view.View.GONE : android.view.View.VISIBLE);
        recoveryStop.setVisibility(running ? android.view.View.VISIBLE : android.view.View.GONE);
        if (!running) {
            recoveryStatus.setText("");
            recoveryStatus.setVisibility(android.view.View.GONE);
            recoveryButton.setText(R.string.mac_lock_recovery_start);
            recoveryButton.setVisibility(android.view.View.VISIBLE);
        } else if (left > 0) {
            String when = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,
                    java.text.DateFormat.SHORT).format(new java.util.Date(MacLockStore.recoveryEndsAt(this)));
            recoveryStatus.setText(getString(R.string.mac_lock_recovery_waiting, when));
            recoveryStatus.setVisibility(android.view.View.VISIBLE);
            recoveryButton.setVisibility(android.view.View.GONE);
        } else {
            recoveryStatus.setText(R.string.mac_lock_recovery_ready);
            recoveryStatus.setVisibility(android.view.View.VISIBLE);
            recoveryButton.setText(R.string.mac_lock_unlock);
            recoveryButton.setVisibility(android.view.View.VISIBLE);
        }
    }

    private void onRecoveryButton() {
        long left = MacLockStore.recoveryMillisLeft(this);
        if (left == 0L) {
            if (MacLockStore.finishRecovery(this)) release();
            showRecovery();
            return;
        }
        long wait = MacLockStore.minutesToWait(this);
        if (wait > 0) {
            recoveryStatus.setText(getString(R.string.mac_lock_wait, (int) wait));
            recoveryStatus.setVisibility(android.view.View.VISIBLE);
            return;
        }
        if (!MacLockStore.startRecovery(this, recoveryCode.getText().toString())) {
            wait = MacLockStore.minutesToWait(this);
            showRecovery();
            recoveryStatus.setText(wait > 0 ? getString(R.string.mac_lock_wait, (int) wait)
                    : getString(R.string.mac_lock_recovery_wrong));
            recoveryStatus.setVisibility(android.view.View.VISIBLE);
            return;
        }
        recoveryCode.setText("");
        showRecovery();
    }

    private void unlock(String answer) {
        long wait = MacLockStore.minutesToWait(this);
        if (wait > 0) {
            message.setText(getString(R.string.mac_lock_wait, (int) wait));
            return;
        }
        if (!MacLockStore.tryAnswer(this, answer)) {
            wait = MacLockStore.minutesToWait(this);
            message.setText(wait > 0 ? getString(R.string.mac_lock_wait, (int) wait)
                    : getString(R.string.mac_lock_wrong));
            return;
        }
        release();
    }

    /** Loosens the managed switches and gives up device ownership; forgets the Mac only then. */
    private void release() {
        String error = null;
        try {
            PolicyStore store = PolicyStore.get(this);
            store.updateManagedChoice(false, false, false, false, false);
            error = UninstallProtectionController.releaseManagedMode(this);
            if ("not-managed".equals(error)) error = null;
        } catch (RuntimeException failed) {
            error = failed.getClass().getSimpleName();
        }
        if (error == null) MacLockStore.finish(this);
        message.setText(error == null ? getString(R.string.mac_lock_done)
                : getString(R.string.mac_lock_failed, error));
    }

    private TextView text(String value, int sp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, dp(8), 0, dp(8));
        return view;
    }

    private ScrollView wrap(LinearLayout column) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(column, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
