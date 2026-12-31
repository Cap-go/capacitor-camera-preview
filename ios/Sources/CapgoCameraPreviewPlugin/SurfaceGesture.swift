struct SurfaceGesture {
    private var pointers = Set<UInt8>()
    private var suppressTap = false
    private var pinching = false

    mutating func down(_ id: UInt8) {
        pointers.insert(id)
        if pointers.count > 1 { suppressTap = true }
    }

    mutating func beginPinch() -> Bool {
        suppressTap = true
        guard !pinching else { return false }
        pinching = true
        return true
    }

    mutating func end(_ id: UInt8, cancelled: Bool) -> Bool {
        guard pointers.remove(id) != nil else { return false }
        // Zoom restarts when a finger is replaced, but focus waits for a new gesture.
        pinching = false
        let tap = !cancelled && !suppressTap
        if pointers.isEmpty { suppressTap = false }
        return tap
    }
}
