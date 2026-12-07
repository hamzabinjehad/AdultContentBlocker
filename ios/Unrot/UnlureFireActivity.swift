import Foundation
#if canImport(ActivityKit)
import ActivityKit

/// The fire at night (BUILD-v2.md, 5): a Live Activity from 20:00 until the day ends, with the
/// fire, the run and a countdown to the moment today counts. Compiled into the app (which starts
/// it) and the UnrotWidget extension (which draws it). Only the number, never what is blocked.
@available(iOS 16.1, *)
struct UnlureFireAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        /// Clean days in a row, ending yesterday.
        var run: Int
        /// What today does at its end: StreakFire.Today's raw value.
        var today: String
        /// When today counts (midnight, or the hour the person's day ends).
        var ends: Date
        /// When the countdown started, for its bar.
        var from: Date
    }

    /// The person's day this activity belongs to (TreeRuns.dayNumber).
    var day: Int
}
#endif
