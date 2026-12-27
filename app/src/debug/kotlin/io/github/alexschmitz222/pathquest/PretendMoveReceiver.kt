// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The motion sensor for the emulator, without opening the app: tools/emu.sh move. Debug builds only. */
class PretendMoveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = RecordingService.pretendMove(context)
}
