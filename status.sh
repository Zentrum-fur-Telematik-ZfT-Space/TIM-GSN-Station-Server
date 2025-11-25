#!/bin/bash

timgsn_server="localhost:7210"

while true; do
 type=$(curl -s $timgsn_server/planning | jq -r '.type')
 time_raw=$(curl -s $timgsn_server/planning | jq -r '.next_event')
 time=$(date --date=$time_raw)
 state=$(curl -s $timgsn_server/status | jq -r '.signal')
 target=$(curl -s $timgsn_server/focusedSatellite | jq -r '.name')
 range=$(curl -s $timgsn_server/status | jq -r '.info.range_rate' | awk '{printf "%.4f", $1}')
 azi=$(curl -s $timgsn_server/status | jq -r '.azimuth' | awk '{printf "%.2f", $1}')
 ele=$(curl -s $timgsn_server/status | jq -r '.elevation' | awk '{printf "%.2f", $1}')

 sat_status=$(curl -s $timgsn_server/status/satellites | jq .)
 sched_status=$(curl -s $timgsn_server/status/scheduling | jq .)
 pass_status=$(curl -s $timgsn_server/status/overpasses | jq .)

 clear
 echo "TIMGSN Insight"
 echo "--------------"
 echo ""
 echo "--Next Event--"
 echo "Type: $type"
 echo "Time: $time_raw"
 echo "Time: $time"
 echo ""
 echo "--Tracking--"
 echo "State:      $state"
 echo "Target:     $target"
 echo "Range Rate: $range"
 echo "Azimuth:    $azi°"
 echo "Elevation:  $ele°"
 echo "Sats: $sat_status"
 echo "Schedule: $sched_status"
 echo "Passes: $pass_status"

 sleep 1 # Wait for 1 seconds before the next update
done