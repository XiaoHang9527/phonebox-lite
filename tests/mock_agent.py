from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import ssl, json, sys, hashlib, socket
from urllib.parse import urlsplit
port=int(sys.argv[1]); cert=sys.argv[2]; key=sys.argv[3]
fp=hashlib.sha256(ssl.PEM_cert_to_DER_cert(open(cert).read())).hexdigest()
token="mock_token_12345678901234567"
claimed=False; ambiguous=0
class Handler(BaseHTTPRequestHandler):
    protocol_version="HTTP/1.1"
    def log_message(self,*args):pass
    def send(self,code,data):
        b=json.dumps(data).encode()
        self.send_response(code); self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(b)));self.end_headers();self.wfile.write(b)
    def do_POST(self):
        global claimed,ambiguous
        path=urlsplit(self.path).path
        n=int(self.headers.get("Content-Length","0"));b=self.rfile.read(n)
        if path=="/api/pair/claim":
            if claimed or json.loads(b).get("code")!="12345678901234567890ab":
                return self.send(403,{})
            claimed=True
            return self.send(200,{"enabled":True,"pc":"mock","token":token,"fingerprint":fp,"port":port,"hosts":[]})
        if self.headers.get("Authorization")!="Bearer "+token:return self.send(403,{})
        if path=="/api/run/no-response":
            ambiguous+=1;self.close_connection=True
            try:self.connection.shutdown(socket.SHUT_RDWR)
            except OSError:pass
            self.connection.close();return
        return self.send(200,{"ok":True})
    def do_GET(self):
        if self.headers.get("Authorization")!="Bearer "+token:return self.send(403,{})
        return self.send(200,{"pc":{"cpu":37},"ambiguousCalls":ambiguous})
server=ThreadingHTTPServer(("127.0.0.1",port),Handler)
ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);ctx.minimum_version=ssl.TLSVersion.TLSv1_2;ctx.load_cert_chain(cert,key)
server.socket=ctx.wrap_socket(server.socket,server_side=True);server.serve_forever()
