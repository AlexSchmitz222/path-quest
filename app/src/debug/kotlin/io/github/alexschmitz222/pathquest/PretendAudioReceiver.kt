// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** A car that connects by Bluetooth, for the emulator: tools/emu.sh audio. Debug builds only. */
class PretendAudioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = RecordingService.pretendAudio(context)
}
