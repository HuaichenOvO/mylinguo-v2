import argparse
import os
import secrets

import uvicorn

from .tokens import MIN_SECRET_KEY_LENGTH, SECRET_KEY_VARIABLE


GENERATED_KEY_BYTES = 48


def ensure_jwt_secret_key() -> bool:
    """Generate a signing key when none is configured, for local runs.

    Returns True when a key was generated. A key too short to pass the startup
    check is treated as absent and replaced. The value only lives in this
    process's environment, so every `serve` invocation signs with a different
    key and tokens issued before a restart stop working.
    """
    configured = os.getenv(SECRET_KEY_VARIABLE, "")
    if len(configured) >= MIN_SECRET_KEY_LENGTH:
        return False

    os.environ[SECRET_KEY_VARIABLE] = secrets.token_urlsafe(GENERATED_KEY_BYTES)
    return True


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="MyLinguo backend CLI")
    subparsers = parser.add_subparsers(dest="command", required=True)

    serve = subparsers.add_parser("serve", help="Start the FastAPI server")
    serve.add_argument("--host", default="127.0.0.1")
    serve.add_argument("--port", type=int, default=8000)
    serve.add_argument("--reload", action="store_true")

    return parser


def main() -> int:
    args = build_parser().parse_args()

    if args.command == "serve":
        if ensure_jwt_secret_key():
            # flush because stdout is block-buffered whenever it is redirected,
            # which would otherwise hide this warning behind uvicorn's output.
            print(
                f"{SECRET_KEY_VARIABLE} was not set, so a temporary one was "
                "generated for this run. Access tokens will stop working when "
                f"the server restarts. Export {SECRET_KEY_VARIABLE} yourself "
                "to keep them valid, and always set it in deployments.",
                flush=True,
            )
        uvicorn.run(
            "app.main:app",
            host=args.host,
            port=args.port,
            reload=args.reload,
        )
        return 0
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
