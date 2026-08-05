import argparse
import json
from typing import Any, Optional
from urllib.parse import quote

import httpx
import uvicorn


def print_json(payload: Any) -> None:
    print(json.dumps(payload, ensure_ascii=False, indent=2))


def request(
    method: str,
    base_url: str,
    key: str,
    value: Optional[str] = None,
) -> int:
    path = f"/api/items/{quote(key, safe='')}"
    try:
        with httpx.Client(base_url=base_url, timeout=5.0) as client:
            response = client.request(
                method,
                path,
                json={"value": value} if value is not None else None,
            )
    except httpx.RequestError as error:
        print_json({"error": f"Cannot reach {base_url}: {error}"})
        return 2

    try:
        payload = response.json()
    except ValueError:
        payload = {"body": response.text}

    print_json(payload)
    return 0 if response.is_success else 1


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="MyLinguo backend CLI")
    subparsers = parser.add_subparsers(dest="command", required=True)

    serve = subparsers.add_parser("serve", help="Start the FastAPI server")
    serve.add_argument("--host", default="127.0.0.1")
    serve.add_argument("--port", type=int, default=8000)
    serve.add_argument("--reload", action="store_true")

    get = subparsers.add_parser("get", help="Get a value by key")
    get.add_argument("key")
    get.add_argument("--url", default="http://127.0.0.1:8000")

    set_command = subparsers.add_parser("set", help="Create or update a value")
    set_command.add_argument("key")
    set_command.add_argument("value")
    set_command.add_argument("--url", default="http://127.0.0.1:8000")

    return parser


def main() -> int:
    args = build_parser().parse_args()

    if args.command == "serve":
        uvicorn.run(
            "app.main:app",
            host=args.host,
            port=args.port,
            reload=args.reload,
        )
        return 0
    if args.command == "get":
        return request("GET", args.url, args.key)
    return request("PUT", args.url, args.key, args.value)


if __name__ == "__main__":
    raise SystemExit(main())
