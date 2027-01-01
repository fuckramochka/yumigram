"""Small deterministic state model for stream lifecycle invariants.

This is not an Android/FileLoader/Media3 replacement. It models only transitions
visible in FileStreamLoadOperation and VideoPlayer source for regression design.
"""
from dataclasses import dataclass
from enum import Enum, auto


class StreamState(Enum):
    NEW = auto()
    OPEN = auto()
    WAITING = auto()
    EOF = auto()
    FAILED = auto()
    CLOSED = auto()


@dataclass
class Stream:
    state: StreamState = StreamState.NEW
    operation: int | None = None
    offset: int = 0
    remaining: int = 0
    available: int = 0
    wake_generation: int = 0
    failed_since: float | None = None

    def open(self, operation: int, size: int, position: int = 0):
        if self.state is not StreamState.NEW or operation is None or not 0 <= position <= size:
            raise ValueError("invalid open")
        self.operation, self.offset, self.remaining = operation, position, size - position
        self.state = StreamState.OPEN if self.remaining else StreamState.EOF

    def read_available(self, n: int):
        # FileStreamLoadOperation.read() returns 0 for a zero-length request
        # before checking opened/EOF/failure state.
        if n == 0:
            return 0
        if self.state in (StreamState.CLOSED, StreamState.EOF):
            return 0
        if self.state is StreamState.FAILED:
            raise IOError("stream failed")
        if n < 0:
            raise ValueError("read length must not be negative")
        amount = min(n, self.remaining, self.available)
        if amount:
            self.offset += amount
            self.available -= amount
            self.remaining -= amount
            self.state = StreamState.EOF if self.remaining == 0 else StreamState.OPEN
            self.failed_since = None
            return amount
        self.state = StreamState.WAITING
        return None

    def add_downloaded(self, n: int):
        if self.state not in (StreamState.CLOSED, StreamState.EOF, StreamState.FAILED):
            self.available = min(self.remaining, self.available + max(0, n))

    def replace_operation(self, old: int, new: int | None):
        if self.state in (StreamState.CLOSED, StreamState.EOF):
            return False
        if self.operation != old:
            return False
        # FileStreamLoadOperation.read() throws before changing loadOperation
        # when FileLoader.loadStreamFile() returns null. Keep this model's prior
        # owner and availability intact on the same failed replacement edge.
        if new is None:
            raise IOError("Unable to resume media stream")
        self.operation = new
        # Downloaded ranges belong to the old FileLoadOperation. The Java
        # adapter asks the replacement for availability again before reading;
        # retaining this count could let the model consume bytes never reported
        # by the replacement operation.
        self.available = 0
        return True

    def notify_data(self, operation: int):
        # FileStreamLoadOperation.newDataAvailable() carries no operation ID.
        # A late callback may wake the current wait; read() then rechecks the
        # current operation and range before consuming bytes.
        if self.state is StreamState.WAITING:
            self.wake_generation += 1
            self.state = StreamState.OPEN
            return True
        return False

    def finished_file_missing(self, now: float):
        if self.state in (StreamState.CLOSED, StreamState.EOF):
            return
        if self.failed_since is None:
            self.failed_since = now
        elif now - self.failed_since >= 5.0:
            self.state = StreamState.FAILED

    def close(self):
        self.state = StreamState.CLOSED
        self.operation = None
        self.wake_generation += 1


@dataclass
class Player:
    generation: int = 0
    player_id: int | None = None
    error_count: int = 0

    def prepare(self, player_id: int):
        self.generation += 1
        self.player_id = player_id
        return self.generation

    def error_callback(self, player_id: int, generation: int):
        if player_id != self.player_id or generation != self.generation:
            return False
        self.error_count += 1
        return True
