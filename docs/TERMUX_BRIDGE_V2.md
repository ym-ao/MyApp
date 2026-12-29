# MyApp ↔ Termux Bridge v2

Protocol version: `2.0`  
Package: `com.example.myapp`

Bridge v2 provides authenticated commands in both directions. It does not require shared-storage access.

## One-time setup

1. In MyApp, open **Builder → Values & Functions → Termux Bridge v2**.
2. Tap **Copy Termux helper (token included)** and paste it into a Termux shell. This defines the `myapp` shell function for the current session. Save it in `~/.bashrc` or `~/.zshrc` if you want it in future sessions; protect that file because it contains the bridge token.
3. Tap **Enable external app commands in Termux**, paste the setup command into Termux, run it, and restart Termux.
4. In MyApp, tap **Allow MyApp to run Termux commands** and grant the Android permission. Termux must be installed and its RunCommandService available.
5. Test with `myapp ping`.

The bridge token is a bearer credential. Do not post it, share it, or commit it to Git. If it is exposed, clear MyApp app data to generate a new token (this also clears local app data, so back up first).

## Termux → MyApp commands

The helper prints Android's broadcast response as JSON in the `data=` field.

```bash
myapp ping                         # protocol and accessibility service availability
myapp status                       # running/paused state and active loadout
myapp get coins                    # read one named MyApp value
myapp getall                       # read all named values
myapp set coins 250                # write a named MyApp value (spaces are supported)
myapp steps                        # inspect active loadout steps as JSON
myapp list                         # legacy alias: run active sequence
myapp run FARM_LOOP job_status     # start saved function; job_status becomes running/done/failed
myapp run @list job_status         # run the active Builder sequence
myapp tap 500 900 80               # dispatch a tap at x=500,y=900 for 80 ms
myapp hold 500 900 1200            # long press for 1.2 seconds
myapp swipe 100 900 800 900 350    # swipe gesture
myapp pause                         # pause active automation
myapp resume                        # resume active automation
myapp loadout 2                     # switch loadout by ID while idle
myapp stop                         # request automation stop and clear queued functions
```

`run` is asynchronous. Read the supplied result value with `myapp get job_status` until it becomes `done` or `failed`. If MyApp is busy, the result value becomes `busy`. The accessibility service must be enabled for automation, tap and run commands. Value reads/writes and `ping` do not require the service to be running.

`steps` returns the active loadout, step count, action types, coordinates, repeat counts, targets and wait settings. It does not expose private files. `hold`, `swipe`/`drag`, `pause`, `resume` and `loadout` provide additional direct control; loadout switching is rejected while an automation job is active.

## MyApp → Termux scripts and returned output

The existing **Run Termux Script** action accepts a status value name and a shell command. For a step named `job`, MyApp writes:

- `job`: `running`, then `done` or `failed`
- `job.stdout`: captured standard output
- `job.stderr`: captured standard error
- `job.exit_code`: numeric process exit code

Each output stream is capped at 12 KB. The script's exit code determines `done`/`failed`.

Example command in a Run Termux Script step:

```bash
result="passed-42"
printf '%s\n' "script completed"
# Use the bridge helper in your Termux shell startup file:
myapp set test_result "$result"
```

After the script finishes, MyApp can read `test_result` in a Read/If Value step. The `job.stdout`, `job.stderr` and `job.exit_code` values are also available in **Values & Functions**. A ready-to-run Termux-side example is included at `examples/termux_bridge_roundtrip.sh`; it changes a timestamped value in MyApp and reads it back.

If a command is launched by MyApp, the Termux script receives the result callback automatically. It does not need to call `myapp set job done` itself.

## Security and limits

- Every receiver command must include the generated token; comparisons are constant-time.
- Value names are limited to 1–80 letters, digits, underscore, dot or hyphen.
- Values and returned output are capped at 16 KB per value; script stdout/stderr capture is capped at 12 KB each.
- The receiver is exported because Termux is a separate application. The token is therefore required for every command.
- Enabling `allow-external-apps=true` permits other apps with Termux's RunCommand permission to request commands. Only grant that permission to apps you trust.
- `tap` and `run` return an accepted response, not a claim that the asynchronous action has already completed. Use `status` or the named result value to check progress.
- The bridge uses Android broadcasts and Termux's documented RunCommandService. Android/Termux versions, permission state, battery restrictions and Termux package variants can affect delivery; verify on the target device.

## Troubleshooting

- `unauthorized`: copy a fresh helper from MyApp; the token may be stale.
- `accessibility_service_not_running`: enable MyApp's accessibility service.
- MyApp Run Termux Script immediately becomes `failed`: install/open Termux, enable external commands, grant MyApp `com.termux.permission.RUN_COMMAND`, and check `job.stderr`.
- No script output: inspect `job.exit_code` and `job.stderr`; output capture is limited to 12 KB per stream.
- `busy`: stop the current automation or wait for it to finish, then retry.
