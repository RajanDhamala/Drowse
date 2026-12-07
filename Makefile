.DEFAULT_GOAL := build

-include .env
ANDROID_HOME ?= $(or $(ANDROID_SDK_ROOT),$(HOME)/Android/Sdk)
export ANDROID_HOME

SMOKE_PROJECT := tools/android-smoke
GRADLE := ./gradlew --no-daemon --console=plain
SMOKE_GRADLE := $(GRADLE) --project-dir $(SMOKE_PROJECT)

.PHONY: setup build test check clean smoke benchmark

setup:
	bash tools/setup-android.sh

build:
	$(GRADLE) :app:assembleDebug

test:
	$(GRADLE) :app:lintDebug :app:testDebugUnitTest

check:
	$(GRADLE) :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
	$(SMOKE_GRADLE) assembleDebug lintDebug testDebugUnitTest

clean:
	$(GRADLE) :app:clean
	$(SMOKE_GRADLE) clean

smoke:
	$(SMOKE_GRADLE) assembleDebug lintDebug testDebugUnitTest

benchmark:
	python3 $(SMOKE_PROJECT)/benchmark.py
