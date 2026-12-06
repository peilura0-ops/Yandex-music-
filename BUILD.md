# Build

This repository uses GitHub Actions to compile a MIDP 2.0 / CLDC 1.1 MIDlet, run ProGuard's Java ME preverification, create the JAR, and generate a matching JAD.

Run it from Actions → Build Nokia 5730 MIDlet → Run workflow, or push a commit to main. The generated JAR and JAD are uploaded as the workflow artifact.

The workflow is a reproducible build attempt; passing CI validates compilation and packaging, not operation on a physical Nokia 5730. Hardware testing still requires installing the generated JAR/JAD on the handset and checking its actual MMAPI codecs, HTTPS certificates, file permissions and network behaviour.

See AUTHENTICATION.md for the Yandex Music API/OAuth boundary.
