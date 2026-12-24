VERSION = 2.0.4

# Expected SHA256 checksums (update these from the checksum.txt file)
CHECKSUM_JAR = fcafcfc2f038d3b6837f6169fb1a1ff58fa67d75dc1461b0045a9f40669df899
CHECKSUM_AARCH64 = f0f7859d78879f06a7628ee847a68de7e77382f90dc7618ee3887af15d9fec63
CHECKSUM_X64 = 86cf220f4020e0a921066a6cc0b20b35d706d560f1ef1b6071da0f72f7662fbf

download-checksum:
	@echo "Downloading checksum.txt file."
	rm -f checksum.txt
	wget https://github.com/k2-fsa/sherpa-onnx/releases/download/v$(VERSION)/checksum.txt
	cat checksum.txt | grep jar

download-libs:
	@echo "Removing existing JAR files..."
	rm -f sherpa-onnx-*.jar
	@echo "Downloading JAR files..."
	wget https://github.com/k2-fsa/sherpa-onnx/releases/download/v$(VERSION)/sherpa-onnx-jvm-$(VERSION).jar
	wget https://github.com/k2-fsa/sherpa-onnx/releases/download/v$(VERSION)/sherpa-onnx-native-lib-linux-aarch64-$(VERSION).jar
	wget https://github.com/k2-fsa/sherpa-onnx/releases/download/v$(VERSION)/sherpa-onnx-native-lib-linux-x64-$(VERSION).jar
	@echo "Verifying checksums..."
	@echo "$(CHECKSUM_JAR)  sherpa-onnx-jvm-$(VERSION).jar" | sha256sum -c -
	@echo "$(CHECKSUM_AARCH64)  sherpa-onnx-native-lib-linux-aarch64-$(VERSION).jar" | sha256sum -c -
	@echo "$(CHECKSUM_X64)  sherpa-onnx-native-lib-linux-x64-$(VERSION).jar" | sha256sum -c -
	@echo "All checksums verified."
