# Android foundation execution status (R02)

## Evidence, not sign-off

Executed CI: https://github.com/djassemb00/LOTM/actions/runs/47453069112

- Tested commit: `077183e533a249d8a3ba2d517b5a52ef83f3750e`.
- JVM/build job145459525700: successful (includes Debug JVM, coverage, release security
  filter/assembly, Debug APK). This does not override the failed emulator job.
- Android API29 google_apis x86_64 Pixel2/software graphics/KVM job145459526117:
  **failed**, with an actual AndroidJUnit4 failure, not just compilation or setup.
- Reported failing case: `mainActivityCanPauseResumeAndRecreate`, about48 seconds.
  ActivityScenario launch timed out while its last observed transition was PRE_ON_CREATE.
- Captured main-thread stack at timeout begins:

```text
android.graphics.HardwareRenderer.nSyncAndDrawFrame(Native Method)
android.graphics.HardwareRenderer.syncAndDrawFrame(HardwareRenderer.java:422)
android.view.ThreadedRenderer.draw(ThreadedRenderer.java:670)
android.view.ViewRootImpl.draw(ViewRootImpl.java:3610)
android.view.ViewRootImpl.performDraw(ViewRootImpl.java:3418)
```

This identifies where the thread was sampled, NOT the root cause, a proven deadlock,
proof of a black screen or a physical-device failure. Do not generalize to all GPUs/APIs.
Do not infer the other cases' full results from a JVM build: inspect raw Android XML.
The artifact `SpaceOdyssey3D-android-foundation-api29` retains XML/HTML, Gradle log and
logcat when generated; GitHub retention is finite. In this workspace GitHub blob/log
redirect downloads failed, so failure details were retrieved from check annotations:
`repos/djassemb00/LOTM/check-runs/145459526117/annotations`.

## What changed

- Actual androidTest dependencies and three AndroidJUnit4 cases for real preference
  opt-in/disable cleanup, separate-engine slot persistence and activity lifecycle.
- Independent emulator job; Gradle exit status and test failures are not ignored.
- Required post-success check for at least three executed/non-skipped test records.
- Failure evidence upload plus escaped/bounded annotations for Gradle, runtime and JUnit.
- Main-thread stack captured only by the test after failed activity launch.

No lifecycle test is skipped/disabled, timeout is not raised to force a green result,
and runtime graphics code is unchanged. R02 remains **in progress / blocked by launch
failure**, and the workflow is not fully green. Debug artifact publication in the other
job still occurs independently; it is not release approval.

## Next bounded investigation

1. Preserve this exact failing environment/command as the reproduction baseline.
2. Compare the launch on a second emulator API/graphics configuration without removing
   the original regression case; collect all thread stacks/frame progress, not a single
   main-thread snapshot, to distinguish expensive drawing from blocking.
3. Isolate HUD/HWUI versus GLSurfaceView synchronization in a diagnostic test build;
   do not disable rendering in the shipped application just to pass a foundation test.
4. Fix an identified cause and rerun the original lifecycle case, then the complete
   three-case suite with XML evidence. Only then update R02 completion status.

This is foundation evidence, not process-death/commit-failure, screenshot golden,
performance, soak, full acceptance, real-device matrix or privacy/legal sign-off.
