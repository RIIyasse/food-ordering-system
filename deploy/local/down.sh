#!/usr/bin/env bash
# Deletes the local kind cluster and everything in it, data included (the volumes live in the node container).
set -euo pipefail
kind delete cluster --name food-ordering
