"""Imita os servidores da TCL e um ar split, para testar o app no emulador sem tocar no ar de verdade.

Uso: python teste/simulador.py   (a versão "debug" do app procura http://10.0.2.2:8787)
Login aceito: teste@exemplo.com / teste123. Criar o arquivo teste/offline faz o ar ignorar comandos.
"""
import base64, hashlib, hmac, json, os, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import quote, unquote

BASE = "http://10.0.2.2:8787"
AQUI = os.path.dirname(os.path.abspath(__file__))
SEGREDO = "segredo-de-teste"
desejado = {}
relatado = {
    "powerSwitch": 0, "targetTemperature": 24, "currentTemperature": 27, "workMode": 1,
    "verticalSwitch": 0, "verticalDirection": 8, "horizontalSwitch": 0, "horizontalDirection": 11,
    "windSpeed": 0, "turbo": 0, "silenceSwitch": 0, "highTemperatureWind": 0, "ECO": 0, "sleep": 0,
    "healthy": 0, "antiMoldew": 0, "softWind": 0, "errorCode": [], "capabilities": [3, 7],
}


def jwt(**campos):
    parte = lambda d: base64.urlsafe_b64encode(json.dumps(d).encode()).decode().rstrip("=")
    return f"{parte({'alg': 'none'})}.{parte(campos)}.x"


class Servidor(BaseHTTPRequestHandler):
    def responder(self, dados, codigo=200):
        corpo = json.dumps(dados).encode()
        self.send_response(codigo)
        self.send_header("content-length", str(len(corpo)))
        self.end_headers()
        self.wfile.write(corpo)

    def assinatura_ok(self, corpo):
        caminho, _, consulta = self.path.partition("?")
        auth = self.headers["Authorization"]
        escopo = auth.split("Credential=")[1].split(",")[0].split("/", 1)[1]
        nomes = auth.split("SignedHeaders=")[1].split(",")[0]
        canonico = "\n".join([
            self.command, quote(caminho, safe="/~"), consulta,
            "".join(f"{n}:{self.headers[n]}\n" for n in nomes.split(";")), nomes, hashlib.sha256(corpo).hexdigest()])
        k = ("AWS4" + SEGREDO).encode()
        for p in escopo.split("/"):
            k = hmac.new(k, p.encode(), hashlib.sha256).digest()
        texto = f"AWS4-HMAC-SHA256\n{self.headers['x-amz-date']}\n{escopo}\n{hashlib.sha256(canonico.encode()).hexdigest()}"
        return "/iotdata/" in escopo and auth.endswith(hmac.new(k, texto.encode(), hashlib.sha256).hexdigest())

    def atender(self):
        corpo = self.rfile.read(int(self.headers.get("content-length") or 0))
        dados = json.loads(corpo) if corpo else {}
        futuro = int(time.time()) + 3600
        rota = self.path
        if rota.startswith("/account/login"):
            ok = dados["username"] == "teste@exemplo.com" and dados["password"] == hashlib.md5(b"teste123").hexdigest()
            return self.responder({"status": 1, "token": jwt(exp=futuro), "user": {"username": "u1"}} if ok else {"status": 2})
        if rota == "/v3/global/cloud_url_get":
            return self.responder({"code": 0, "data": {"cloud_region": "us-east-1", "cloud_url": BASE, "device_url": BASE}})
        if rota == "/v3/auth/refresh_tokens":
            return self.responder({"code": 0, "data": {
                "saasToken": jwt(expiredDate=futuro), "cognitoToken": jwt(exp=futuro, sub="us-east-1:id")}})
        if rota == "/v3/user/get_things":
            h = self.headers
            if h["sign"] != hashlib.md5((h["timestamp"] + h["nonce"] + h["accesstoken"]).encode()).hexdigest():
                return self.responder({}, 401)
            return self.responder({"code": 0, "data": [
                {"deviceId": "ar-1", "nickName": "Ar do quarto", "category": "AC", "deviceType": "Split AC",
                 "labels": [{"labelKey": "room", "labelValue": "Bedroom"}]},
                {"deviceId": "tv-1", "nickName": "TV", "category": "TV", "deviceType": "TCL-TV"}]})
        if rota == "/" and "GetCredentialsForIdentity" in self.headers.get("X-Amz-Target", ""):
            return self.responder({"IdentityId": "x", "Credentials": {
                "AccessKeyId": "AK", "SecretKey": SEGREDO, "SessionToken": "ST", "Expiration": futuro + 0.5}})
        if not self.assinatura_ok(corpo):
            print("ASSINATURA RECUSADA", rota, flush=True)
            return self.responder({"message": "assinatura"}, 403)
        if self.command == "GET" and rota == "/things/ar-1/shadow":
            if not os.path.exists(os.path.join(AQUI, "offline")):
                relatado.update(desejado)
                desejado.clear()
            return self.responder({"state": {"reported": relatado, "desired": desejado, "delta": desejado}})
        if self.command == "POST" and unquote(rota) == "/topics/$aws/things/ar-1/shadow/update?qos=1":
            print("COMANDO", dados["state"]["desired"], flush=True)
            desejado.update(dados["state"]["desired"])
            return self.responder({"message": "OK"})
        self.responder({}, 404)

    do_GET = do_POST = atender

    def log_message(self, *a):
        pass


ThreadingHTTPServer(("127.0.0.1", 8787), Servidor).serve_forever()
