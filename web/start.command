#!/bin/bash
# Launch the local player without changing the system Node installation.
set -euo pipefail
cd "$(dirname "$0")/.."
export NO_PROXY="localhost,127.0.0.1,${NO_PROXY:-${no_proxy:-}}"
export no_proxy="$NO_PROXY"
for runtime in "$(command -v node || true)" "$HOME"/.nvm/versions/node/v*/bin/node /opt/homebrew/bin/node /usr/local/bin/node; do
  [[ -x "$runtime" ]] || continue
  if "$runtime" --help | grep -- '--use-env-proxy' > /dev/null; then
    exec "$runtime" --use-env-proxy web/server.mjs
  fi
done
echo "Install a Node version with --use-env-proxy support, or run node web/server.mjs for a direct connection." >&2
exit 1
