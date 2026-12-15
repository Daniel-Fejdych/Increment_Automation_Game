#!/usr/bin/env bash
#
# Dependency-free build script (only needs a JDK 21+). Maven is the primary
# build (see pom.xml); this script exists for environments without Maven or
# network access. It uses the jars in ./lib.
#
#   ./build.sh            compile main + test sources and run the tests
#   ./build.sh compile    compile only
#   ./build.sh test       compile and run tests
#   ./build.sh run [args] compile and start the game (args passed to Game)
#   ./build.sh save-editor <save.json> [args]   run the save editor tool
#   ./build.sh progression-editor [args]        run the progression editor tool
#   ./build.sh check-campaign <id|dir> [-v]     check a progression for deadlocks and other problems
#   ./build.sh jar        compile and build out/increment-automation-game.jar
#   ./build.sh clean      remove the out/ directory
#
set -euo pipefail
cd "$(dirname "$0")"

OUT=out
MAIN_OUT=$OUT/classes
TEST_OUT=$OUT/test-classes
LIB=lib
GSON=$(ls $LIB/gson-*.jar | head -n1)
JUNIT=$(ls $LIB/junit-*.jar | head -n1)
HAMCREST=$(ls $LIB/hamcrest-*.jar | head -n1)
MODULE=automationGame
SEP=':'
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=';';; esac

compile() {
    echo ">> Compiling main sources"
    mkdir -p "$MAIN_OUT"
    javac -d "$MAIN_OUT" --release 21 -Xlint:all,-classfile -encoding UTF-8 \
        --module-path "$GSON" \
        $(find src/main/java -name '*.java')
    # copy resources (JSON content) next to the classes
    (cd src/main/resources && find . -type f -exec cp --parents {} "../../../$MAIN_OUT/" \;)
}

compile_tests() {
    echo ">> Compiling test sources"
    mkdir -p "$TEST_OUT"
    # Tests live in the same package as the module; patch them into the module
    # and let it read the unnamed module that contains JUnit.
    javac -d "$TEST_OUT" --release 21 -encoding UTF-8 \
        --module-path "$MAIN_OUT$SEP$GSON" \
        --patch-module "$MODULE=src/test/java" \
        --add-modules "$MODULE" \
        --add-reads "$MODULE=ALL-UNNAMED" \
        -cp "$JUNIT$SEP$HAMCREST" \
        $(find src/test/java -name '*.java')
    # test resources (fixtures) next to the test classes
    if [ -d src/test/resources ]; then
        (cd src/test/resources && find . -type f -exec cp --parents {} "../../../$TEST_OUT/" \;)
    fi
}

run_tests() {
    echo ">> Running tests"
    local classes opens pkg
    classes=$(cd "$TEST_OUT" && find . -name '*Test.class' | sed 's#^\./##; s#\.class$##; s#/#.#g' | sort)
    # JUnit (on the class path) must be able to reflect into every test package of the module.
    opens=""
    for pkg in $(cd src/test/java && find . -name '*.java' -exec dirname {} \; | sort -u | sed 's#^\./##; s#/#.#g'); do
        opens="$opens --add-opens $MODULE/$pkg=ALL-UNNAMED"
    done
    java -Djava.awt.headless=true \
        --module-path "$MAIN_OUT$SEP$GSON" \
        --patch-module "$MODULE=$TEST_OUT" \
        --add-modules "$MODULE" \
        --add-reads "$MODULE=ALL-UNNAMED" \
        $opens \
        -cp "$JUNIT$SEP$HAMCREST" \
        org.junit.runner.JUnitCore $classes
}

case "${1:-all}" in
    clean)
        rm -rf "$OUT" ;;
    compile)
        compile ;;
    test|all)
        compile; compile_tests; run_tests ;;
    run)
        shift; compile
        java --module-path "$MAIN_OUT$SEP$GSON" -m "$MODULE/automationGame.Game" "$@" ;;
    save-editor)
        shift; compile
        java --module-path "$MAIN_OUT$SEP$GSON" -m "$MODULE/automationGame.tools.SaveEditor" "$@" ;;
    progression-editor)
        shift; compile
        java --module-path "$MAIN_OUT$SEP$GSON" -m "$MODULE/automationGame.tools.ProgressionEditor" "$@" ;;
    check-campaign)
        shift; compile
        java --module-path "$MAIN_OUT$SEP$GSON" -m "$MODULE/automationGame.tools.CampaignChecker" "$@" ;;
    jar)
        compile
        jar --create --file "$OUT/increment-automation-game.jar" \
            --main-class automationGame.Game -C "$MAIN_OUT" .
        echo "Built $OUT/increment-automation-game.jar (run with: java -p $OUT/increment-automation-game.jar$SEP$GSON -m $MODULE)" ;;
    *)
        echo "Unknown target: $1" >&2; exit 2 ;;
esac
