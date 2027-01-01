#!/data/data/com.termux/files/usr/bin/bash
# Run from Termux after installing the MyApp `myapp` helper.
# Demonstrates Termux writing a changed value back into MyApp.
set -euo pipefail

new_value="termux-$(date +%s)"
myapp set bridge_test_value "$new_value"
printf 'Wrote bridge_test_value=%s into MyApp\n' "$new_value"
myapp get bridge_test_value
