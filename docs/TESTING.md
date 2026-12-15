# Household controls checklist

Record the build commit, Android versions, Home Assistant version and a pass, fail or blocked result for each row. Use demo fixtures first. Agree on the test lamps and time before a live run.

| Scenario | Expected result |
| --- | --- |
| Fresh install | Demo works without a server. Cancelling login leaves a retry path. |
| Two phones | Each user sees their own layout. A change on one reaches the other without refresh. |
| Rapid dimming | Final brightness matches the last drag. Commands stay bounded. |
| Cool to warm | Film and Gezellig restore warm white. Brightness-only lights still dim. |
| One offline lamp | Other targets succeed. The missing lamp is named. |
| All off | Cancelling does nothing. Confirming affects only configured targets. |
| Wi-Fi loss during a command | Pending state clears. Reconnection refreshes state without repeating actions. |
| Server restart and app restart | Rooms survive. Old states are marked stale until synchronization. |
| Account removal | Tokens are cleared. Local layout preferences stay scoped to the server and user until app data is cleared. |
| Accessibility | TalkBack announces each control and state. Large text fits a narrow phone. |

For a local latency check, record tap-to-feedback and tap-to-confirmed-state separately over ten toggles. Report median and worst case, including any timeouts. Do not include production logs. Restore the original lamp settings after the test.
