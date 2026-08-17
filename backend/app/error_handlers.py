"""Application-wide exception handlers."""

from fastapi import FastAPI, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

# Pydantic reports the offending value in `input` and sometimes in `ctx`, and
# FastAPI serializes both by default. For a rejected login or registration that
# value is the plain password — and 4xx bodies routinely end up in crash
# reports, gateway logs and APM traces. Only the machine-readable fields that
# name the problem are kept.
SAFE_ERROR_FIELDS = ("type", "loc", "msg")


def _sanitize(error: dict) -> dict:
    return {field: error[field] for field in SAFE_ERROR_FIELDS if field in error}


async def handle_request_validation_error(
    _: Request,
    exception: RequestValidationError,
) -> JSONResponse:
    return JSONResponse(
        status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
        content={"detail": [_sanitize(error) for error in exception.errors()]},
    )


def register_error_handlers(app: FastAPI) -> None:
    app.add_exception_handler(
        RequestValidationError,
        handle_request_validation_error,
    )
