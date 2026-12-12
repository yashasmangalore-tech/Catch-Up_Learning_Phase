package com.example.campusradar

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the UI needs to draw the radar. */
data class RadarState(
    val tracking: Boolean = false,   // is the foreground service running?
    val hasFix: Boolean = false,     // have we received at least one GPS location?
    val distanceM: Double = 0.0,     // distance to prey in metres
    val bearingDeg: Double = 0.0,    // direction to prey, 0 = true north
    val zone: Zone = Zone.COLD,
    val headingDeg: Float = 0f,      // where the phone is pointing (compass)
    val accuracyM: Float = 0f        // GPS accuracy reported by the phone
)

/**
 * A single shared place for data.
 * The Service writes into it, the UI reads from it.
 */
object TrackingRepository {
    private val _state = MutableStateFlow(RadarState())
    val state: StateFlow<RadarState> = _state.asStateFlow()

    fun update(block: (RadarState) -> RadarState) {
        _state.update(block)
    }

    fun reset() {
        _state.value = RadarState()
    }
}
