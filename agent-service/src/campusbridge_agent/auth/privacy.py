import re

CREDENTIAL = re.compile(r"(?i)\b(?:Bearer\s+)?eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+")


def strip_credentials(text: str, bearer: str = "") -> str:
    if bearer:
        text = text.replace(bearer, "[credential]")
    return CREDENTIAL.sub("[credential]", text)
