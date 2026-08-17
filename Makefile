.PHONY: build
build-docker:
	docker build -t build-example:test-reports . --target scratch-report --output type=local,dest=./surefire-reports
	docker build -t build-example:latest .
