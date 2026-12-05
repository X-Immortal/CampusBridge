#!/usr/bin/env python3
# 向可重建的本地演示环境上传测试头像并发布带图帖子。
import argparse
import http.cookiejar
import json
import os
import struct
import urllib.parse
import urllib.request
import uuid
import zlib


def image_bytes():
    def chunk(kind, data):
        return (struct.pack(">I", len(data)) + kind + data
                + struct.pack(">I", zlib.crc32(kind + data)))
    return (bytes.fromhex("89504e470d0a1a0a")
            + chunk(b"IHDR", struct.pack(">IIBBBBB", 32, 32, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress((b"\0" + b"\x35\x78\xb5" * 32) * 32))
            + chunk(b"IEND", b""))


def main():
    parser = argparse.ArgumentParser(description="上传测试头像并发布演示帖子")
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--email", default="chenyue@campusbridge.test")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")
    origin = urllib.parse.urlsplit(base)
    if origin.scheme != "https" and origin.hostname not in {"127.0.0.1", "localhost", "::1"}:
        parser.error("远程演示服务需要 HTTPS")
    jar = http.cookiejar.CookieJar()
    client = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    token = None

    def request(path, body=None, content_type="application/json", csrf=None):
        headers = {"Content-Type": content_type}
        if csrf:
            headers["X-XSRF-TOKEN"] = csrf
            # urllib 对本机 HTTP 也执行 Secure 限制，显式回传刚取得的同源 CSRF Cookie。
            headers["Cookie"] = "XSRF-TOKEN=" + csrf
        if token:
            headers["Authorization"] = "Bearer " + token
        req = urllib.request.Request(base + "/api/v1" + path, body, headers, method="POST" if body is not None else "GET")
        with client.open(req, timeout=30) as response:
            result = json.load(response)
        if result.get("code") != "SUCCESS":
            raise RuntimeError(result.get("message", "业务提交失败"))
        return result.get("data")

    csrf = request("/auth/csrf")
    login = request("/auth/login", json.dumps({
        "email": args.email,
        "password": os.environ.get("CAMPUSBRIDGE_DEMO_PASSWORD", "password")
    }).encode(), csrf=csrf)
    token = login["accessToken"]

    def upload(path, data=None):
        boundary = uuid.uuid4().hex
        parts = []
        if data is not None:
            parts.append(("--" + boundary + "\r\n"
                          'Content-Disposition: form-data; name="data"\r\n'
                          "Content-Type: application/json\r\n\r\n"
                          + json.dumps(data, ensure_ascii=False) + "\r\n").encode())
        name = "file" if data is None else "files"
        parts.append(("--" + boundary + "\r\n"
                      + f'Content-Disposition: form-data; name="{name}"; filename="demo.png"\r\n'
                      + "Content-Type: image/png\r\n\r\n").encode())
        parts.append(image_bytes())
        parts.append(("\r\n--" + boundary + "--\r\n").encode())
        return request(path, b"".join(parts), "multipart/form-data; boundary=" + boundary)

    upload("/users/me/avatar")
    post = upload("/posts", {
        "category": "CAMPUS_SOCIAL",
        "title": "本地图片演示",
        "content": "此帖子及图片用于开发验收，可在重建演示环境时清除。"
    })
    print("已上传测试头像并发布演示帖子：" + str(post))


if __name__ == "__main__":
    main()
