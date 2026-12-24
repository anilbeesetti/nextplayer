# Cast V2 sender

A Kotlin/JVM library for playing receiver-accessible media on the Google Cast Default Media Receiver. It builds with the repository's Gradle wrapper and has no Next Player module dependencies. Protocol Buffers Lite and Kotlin serialization are implementation dependencies.

A caller supplies a resolved Cast receiver address and port. Run the blocking session operations off the UI thread. Call `open()` to authenticate the receiver and launch the receiver app. It returns the local address of the Cast connection, which a caller can use to build a URL for a locally hosted file. Call `load()` once, then use a single reader to consume `readStatus()` updates. Playback commands can run concurrently with that reader. Use `disconnect()` to stop the receiver app and close the session, or `close()` to abort the connection. Always close the session after a failure.

Next Player handles Android network permissions and discovery, serves local media and adapts the session to Media3 in `feature/player`. The receiver must be able to reach and decode the supplied media. Queueing, transcoding, and track selection are outside this library's current interface.
