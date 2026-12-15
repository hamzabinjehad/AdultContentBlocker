package app.hisn.android.nativeshell

import app.hisn.android.SetupTrial
import org.junit.Test

class SetupTrialTest {
    @Test fun onlyTheRequestedAppCanCompleteATrial() {
        val trial = SetupTrial()
        trial.mark("chosen")
        val unrelated = trial.begin("chosen")
        trial.mark(null)
        trial.mark("other")
        check(!trial.finish(unrelated))
        val current = trial.begin("chosen")
        trial.mark("chosen")
        check(trial.finish(current))
        check(!trial.finish(current))
    }

    @Test fun retriesDoNotReusePreviousResults() {
        val trial = SetupTrial()
        val previous = trial.begin("first")
        trial.mark("first")
        val next = trial.begin("second")
        check(!trial.finish(previous))
        check(!trial.finish(next))
        val last = trial.begin("third")
        check(!trial.finish(next))
        trial.mark("third")
        check(trial.finish(last))
        check(!SetupTrial().finish(last))
    }

    @Test fun lateOrCancelledTestsDoNotCount() {
        var clock = 0L
        val trial = SetupTrial { clock }
        val late = trial.begin("chosen")
        clock += 121_000_000_000L
        trial.mark("chosen")
        check(!trial.finish(late))
        val cancelled = trial.begin("chosen")
        check(!trial.finish(cancelled))
        trial.mark("chosen")
        check(!trial.finish(cancelled))
    }
}
