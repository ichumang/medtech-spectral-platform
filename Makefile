# Build and verification of the public part. JDK 21 and Python 3.13 with
# python/requirements.txt; no Maven/Gradle dependencies (docs/architecture.md).
# `make all` runs everything CI runs and stops at the first failure. 

JAVAC  ?= javac
JAVA   ?= java
PYTHON ?= python3
BUILD  := build
CLS    := $(BUILD)/classes
MAIN_SRC   := $(shell find java/src/main/java -name '*.java')
TEST_SRC   := $(shell find java/src/test/java -name '*.java')
TEST_CLASSES = $(shell find java/src/test/java -name '*Test.java' -not -path '*/testkit/*' | sed 's|java/src/test/java/||; s|\.java$$||; s|/|.|g' | sort)
JFLAGS := --release 21 -encoding UTF-8 -Xlint:all,-serial -Werror
JAVA_RUN = $(JAVA) -XX:+UseSerialGC -Xss4m

.PHONY: all java-build java-test java-coverage golden mutation py-test trace sbom clean

all: java-test java-coverage golden mutation py-test sbom trace

java-build:
	@mkdir -p $(CLS)/main $(CLS)/legacy $(CLS)/test
	$(JAVAC) $(JFLAGS) -d $(CLS)/main $(MAIN_SRC)
	$(JAVAC) --release 21 -encoding UTF-8 -nowarn -d $(CLS)/legacy java/legacy/fftcta/FFTcta.java
	$(JAVAC) $(JFLAGS) -cp $(CLS)/main -d $(CLS)/test $(TEST_SRC)

TEST_CP := $(CLS)/main:$(CLS)/legacy:$(CLS)/test

java-test: java-build
	$(JAVA_RUN) -cp $(TEST_CP) io.github.ichumang.spectral.testkit.Runner $(TEST_CLASSES) > $(BUILD)/java_tests.log; \
	  s=$$?; grep FAIL $(BUILD)/java_tests.log || true; tail -1 $(BUILD)/java_tests.log; exit $$s

java-coverage: java-build
	sh tools/fetch_jacoco.sh
	rm -f $(BUILD)/jacoco.exec
	$(JAVA_RUN) -javaagent:$(BUILD)/tools/jacoco/lib/jacocoagent.jar=destfile=$(BUILD)/jacoco.exec,includes=io.github.ichumang.spectral.* \
	  -cp $(TEST_CP) io.github.ichumang.spectral.testkit.Runner $(TEST_CLASSES) > $(BUILD)/java_cov_run.log
	$(JAVA) -jar $(BUILD)/tools/jacoco/lib/jacococli.jar report $(BUILD)/jacoco.exec --classfiles $(CLS)/main \
	  --sourcefiles java/src/main/java --csv $(BUILD)/java_coverage.csv --quiet
	$(PYTHON) tools/coverage_summary.py $(BUILD)/java_coverage.csv $(BUILD)/java_coverage.json

golden: java-build
	$(JAVA_RUN) -cp $(CLS)/main io.github.ichumang.spectral.cli.GoldenVectors $(BUILD)/golden.json

mutation: java-build
	$(PYTHON) tools/mutation_check.py > $(BUILD)/mutation.log; s=$$?; tail -1 $(BUILD)/mutation.log; exit $$s

py-test: golden
	$(PYTHON) -m pytest -q -p no:cacheprovider python/tests --junitxml=$(BUILD)/pytest.xml

sbom:
	$(PYTHON) tools/sbom.py

trace:
	$(PYTHON) tools/trace.py --public

clean:
	rm -rf $(BUILD)
