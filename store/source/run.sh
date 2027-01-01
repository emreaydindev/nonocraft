# run.sh <udid> <lang> <prefix> <version> <tests...>
# Needs SHOTS_DIR (working folder, with the demo password in a file "pw": never commit it) and BUILD (folder of demo-dd)
B=$BUILD; D=$SHOTS_DIR
export TEST_RUNNER_L=$2 TEST_RUNNER_DIR=$D/ TEST_RUNNER_PRE=$3 TEST_RUNNER_V=$4 TEST_RUNNER_PW=$(cat $D/pw)
u=$1; l=$2; p=$3; shift 4; a=(); for t in "$@"; do a+=(-only-testing:NonocraftUITests/StoreShots/$t); done
xcodebuild test-without-building -xctestrun "$(ls "$B"/demo-dd/Build/Products/*.xctestrun | head -1)" -destination "platform=iOS Simulator,id=$u" "${a[@]}" > $D/run_$p$l.log 2>&1
grep -E "SHOT|error:|passed|failed|BOARD" $D/run_$p$l.log | cut -c1-260 | head -30
