#!/usr/bin/env bash

set -euo pipefail

script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
project_root="$(cd -- "${script_dir}/.." && pwd)"
backend_python="${project_root}/backend/.venv/bin/python"

if [[ ! -x "${backend_python}" ]]; then
    echo "Backend virtual environment not found at ${backend_python}." >&2
    echo "Create it and install backend/requirements.txt before starting the server." >&2
    exit 1
fi

cd "${project_root}"
exec "${backend_python}" backend/manage.py serve --host 0.0.0.0 --port 8000 "$@"
