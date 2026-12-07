"""
Gymnasium wrapper around the Java game.

Flow:
  Python                       Java (RLBridge)
  ------                       ---------------
  env = GladiatorEnv()  --->   waits on port 5555, accepts connection
  env.step(action)      --->   "STEP mx mz turn attack"
                        <---   "OBS v0..v13 reward done"

Note: on Day 3 the bridge does NOT yet implement RESET, so env.reset() just
returns the first observation received. Reward is always 0 and done is False
until the next wave of bridge work on Day 4.
"""

import socket
import numpy as np
import gymnasium as gym
from gymnasium import spaces

OBS_LENGTH = 14   # must match Observation.LENGTH in Java


class GladiatorEnv(gym.Env):

    metadata = {"render_modes": []}

    def __init__(self, host: str = "127.0.0.1", port: int = 5555):
        super().__init__()

        # Action: [move_x, move_z, turn, attack]
        #   move_x, move_z, turn in [-1, 1]
        #   attack: use >0.5 as the "pressed" threshold
        self.action_space = spaces.Box(
            low=np.array([-1, -1, -1, 0], dtype=np.float32),
            high=np.array([ 1,  1,  1, 1], dtype=np.float32),
        )

        # Observation: 14 floats, roughly in [-1, 1]
        self.observation_space = spaces.Box(
            low=-1.0, high=1.0, shape=(OBS_LENGTH,), dtype=np.float32,
        )

        self._sock = socket.create_connection((host, port))
        # Wrap the socket so we can read line-by-line.
        self._rfile = self._sock.makefile("r", encoding="utf-8", newline="\n")
        self._wfile = self._sock.makefile("w", encoding="utf-8", newline="\n")

    # ---------------- Gym API ----------------

    def reset(self, *, seed=None, options=None):
        super().reset(seed=seed)
        self._wfile.write("RESET\n")
        self._wfile.flush()

        reply = self._rfile.readline()
        if not reply:
            raise ConnectionError("Java bridge closed the connection during RESET")

        tok = reply.strip().split()
        if tok[0] != "OBS" or len(tok) != 1 + OBS_LENGTH + 2:
            raise ValueError(f"Bad RESET reply from Java: {reply!r}")

        obs = np.array([float(x) for x in tok[1:1 + OBS_LENGTH]], dtype=np.float32)
        return obs, {}

    def step(self, action):
        action = np.asarray(action, dtype=np.float32).flatten()
        obs, reward, done, info = self._send_step(action)
        truncated = False
        return obs, reward, done, truncated, info

    def close(self):
        try:
            self._wfile.write("QUIT\n")
            self._wfile.flush()
        except Exception:
            pass
        try:
            self._sock.close()
        except Exception:
            pass

    # ---------------- bridge helpers ----------------

    def _send_step(self, action):
        mx, mz, turn, atk_raw = action[0], action[1], action[2], action[3]
        atk = 1 if atk_raw > 0.5 else 0

        line = f"STEP {mx:.4f} {mz:.4f} {turn:.4f} {atk}\n"
        self._wfile.write(line)
        self._wfile.flush()

        reply = self._rfile.readline()
        if not reply:
            raise ConnectionError("Java bridge closed the connection")

        tok = reply.strip().split()
        # Expect: "OBS" + 14 obs + reward + done
        if tok[0] != "OBS" or len(tok) != 1 + OBS_LENGTH + 2:
            raise ValueError(f"Bad reply from Java: {reply!r}")

        obs    = np.array([float(x) for x in tok[1:1 + OBS_LENGTH]], dtype=np.float32)
        
        
        reward = float(tok[1 + OBS_LENGTH])
        done   = tok[2 + OBS_LENGTH].lower() == "true"
        return obs, reward, done, {}
