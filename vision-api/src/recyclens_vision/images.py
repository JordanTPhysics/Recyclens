from io import BytesIO

from PIL import Image, ImageOps, UnidentifiedImageError

from recyclens_vision.problems import ApiProblem

MAX_JPEG_BYTES = 5 * 1024 * 1024
MAX_DIMENSION_PX = 8000
TARGET_LONG_EDGE_PX = 1568
JPEG_QUALITY = 85


def looks_like_jpeg(data: bytes) -> bool:
    return len(data) >= 3 and data[0] == 0xFF and data[1] == 0xD8 and data[2] == 0xFF


def prepare_jpeg(data: bytes) -> bytes:
    if len(data) > MAX_JPEG_BYTES:
        raise ApiProblem(
            status=413,
            code="image_too_large",
            title="Image too large",
            detail="Upload a JPEG of 5 MB or smaller.",
        )
    if not looks_like_jpeg(data):
        raise ApiProblem(
            status=415,
            code="image_unsupported_type",
            title="Unsupported image type",
            detail="Upload a JPEG image.",
        )
    try:
        with Image.open(BytesIO(data)) as source:
            image = ImageOps.exif_transpose(source)
            if image.width > MAX_DIMENSION_PX or image.height > MAX_DIMENSION_PX:
                raise ApiProblem(
                    status=400,
                    code="validation_failed",
                    title="Request validation failed",
                    detail="Image dimensions must be 8000 px or smaller on each side.",
                    errors=[{"field": "image", "message": "dimensions exceed 8000 px"}],
                )
            rgb = image.convert("RGB")
            rgb.thumbnail((TARGET_LONG_EDGE_PX, TARGET_LONG_EDGE_PX))
            output = BytesIO()
            rgb.save(output, format="JPEG", quality=JPEG_QUALITY, optimize=True)
            return output.getvalue()
    except ApiProblem:
        raise
    except (UnidentifiedImageError, OSError, ValueError) as error:
        raise ApiProblem(
            status=415,
            code="image_unsupported_type",
            title="Unsupported image type",
            detail="The upload could not be decoded as a JPEG.",
        ) from error
