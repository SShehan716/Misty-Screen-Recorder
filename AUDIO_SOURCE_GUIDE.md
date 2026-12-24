# Audio Source Guide

The Sound tile on the home screen offers System, Mic, System + mic and Off. The
source is saved as `saved_audio_source` under the labels below
(`RecordingSettings.getAudioSourceOptions()`); Off is the separate `audio_enabled`
setting. Recordings started from the Quick Settings tile use the same choice.

| Saved label | HBRecorder value | How it is captured | Needs |
|---|---|---|---|
| Microphone | `MIC` | `MediaRecorder` audio track | `RECORD_AUDIO` |
| System audio | `SYSTEM` | `InternalAudioCapture` (AudioPlaybackCapture), muxed after stop | Android 10+, `RECORD_AUDIO` |
| System + Mic | `SYSTEM_AND_MIC` | Same, with the mic mixed into the system audio | Android 10+, `RECORD_AUDIO` |

On Android 9 and lower only "Microphone" is offered; a saved system-audio
choice falls back to the mic in `ScreenRecordService`. Old saved values
"Voice Call" and "Default" still map to `VOICE_CALL` / `DEFAULT`.

## How system audio works

1. `ScreenRecordService` records video only (to a temp file in
   `files/unsaved_recordings`, unique per recording) while `InternalAudioCapture` reads playback audio
   with `AudioPlaybackCaptureConfiguration` (usages MEDIA, GAME, UNKNOWN) and
   encodes it to AAC in a temp `.m4a`.
2. Audio timestamps come from the sample count. The capture loop never drops a
   chunk when the encoder is busy, and pads with silence when capture falls
   behind wall-clock time, so the audio track stays as long as the video and
   in sync (pause time is excluded).
3. On stop, the audio is finished and muxed with the video (`AvMuxer`) on a
   background thread, then `HBRecorderOnComplete` fires.
4. If the final file can't be written, the temp files are kept and
   `SAVE_FAILED_ERROR` is reported. `RecordingController.recoverUnsaved()`
   (run when the main screen opens) finishes them via `UnsavedRecordings`.
5. Free space is checked every 3 s; the recording stops while the final copy
   still fits (it needs about twice the space until it's saved).

## Limitations

- Apps can opt out of playback capture (`allowAudioPlaybackCapture=false`,
  or audio usages other than media/game/unknown, e.g. voice calls). Their
  sound is not recorded.
- If capture can't start, or the microphone permission is denied, the recording
  continues as video only and the user is told (`WARNING_NO_AUDIO`).
- WebM/VP8 is not offered: neither `MediaRecorder` nor `MediaMuxer` can put our
  AAC audio in it, so those recordings had no sound.

## Verifying

Play a clip whose screen flashes white exactly while a beep plays, record it
with "System audio", then compare flash onsets (ffmpeg `signalstats` YAVG)
with beep onsets (`silencedetect`). On the API 36 emulator they line up
within about 30 ms, and the audio and video durations match.
