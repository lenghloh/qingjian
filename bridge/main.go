package main

/*
#include <stdlib.h>
*/
import "C"
import (
	"bytes"
	"context"
	"crypto/tls"
	"crypto/x509"
	"encoding/base64"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/netip"
	"os"
	"runtime/debug"
	"strings"
	"sync"
	"tailscale.com/net/netmon"
	"tailscale.com/tsnet"
	"time"
)

var mu sync.Mutex
var srv *tsnet.Server
var localAddr string
var idle *time.Timer
var gen int

func init() {
	netmon.UpdateLastKnownDefaultRouteInterface("android0")
	netmon.RegisterInterfaceGetter(func() ([]netmon.Interface, error) {
		ip := net.ParseIP(localAddr)
		if ip == nil {
			return nil, fmt.Errorf("network unavailable")
		}
		bits := 128
		if ip.To4() != nil {
			bits = 32
		}
		return []netmon.Interface{{Interface: &net.Interface{Index: 1, MTU: 1500, Name: "android0", Flags: net.FlagUp | net.FlagRunning}, AltAddrs: []net.Addr{&net.IPNet{IP: ip, Mask: net.CIDRMask(bits, bits)}}}}, nil
	})
}
func stop() {
	if srv != nil {
		srv.Close()
		srv = nil
		debug.FreeOSMemory()
	}
}
func request(dir, ip, host, token, cert, route, data string) (result string) {
	mu.Lock()
	defer mu.Unlock()
	defer func() {
		if recover() != nil {
			result = "ERR"
		}
	}()
	gen++
	g := gen
	if idle != nil {
		idle.Stop()
	}
	if route == "stop" {
		stop()
		return "OK"
	}
	defer func() {
		delay := 12 * time.Second
		if route == "login" && strings.HasPrefix(result, "https://") {
			delay = 4 * time.Minute
		}
		idle = time.AfterFunc(delay, func() {
			mu.Lock()
			defer mu.Unlock()
			if g == gen {
				stop()
			}
		})
	}()
	if ip != localAddr {
		stop()
		localAddr = ip
	}
	if srv == nil {
		os.MkdirAll(dir, 0700)
		for _, k := range []string{"HOME", "TMPDIR", "TS_LOGS_DIR", "XDG_CONFIG_HOME", "XDG_CACHE_HOME"} {
			os.Setenv(k, dir)
		}
		os.Setenv("TS_NO_LOGS_NO_SUPPORT", "true")
		srv = &tsnet.Server{Dir: dir, Hostname: "qingjian-phone", UserLogf: func(string, ...any) {}}
		if err := srv.Start(); err != nil {
			srv = nil
			return "ERR"
		}
	}
	ctx, cancel := context.WithTimeout(context.Background(), 45*time.Second)
	defer cancel()
	if route == "login" {
		lc, err := srv.LocalClient()
		if err != nil {
			return "ERR"
		}
		for i := 0; i < 55; i++ {
			st, e := lc.Status(ctx)
			if e == nil {
				if st.BackendState == "Running" {
					return "OK"
				}
				if strings.HasPrefix(st.AuthURL, "https://login.tailscale.com/") {
					return st.AuthURL
				}
			}
			time.Sleep(300 * time.Millisecond)
		}
		return "ERR"
	}
	addr, e := netip.ParseAddr(host)
	if e != nil || !netip.MustParsePrefix("100.64.0.0/10").Contains(addr) {
		return "ERR"
	}
	if route != "/activate" && route != "/append" && route != "/summary" && route != "/apk" && route != "/receipt" && route != "/changes" && route != "/image" && route != "/edit" {
		return "ERR"
	}
	raw, e := base64.StdEncoding.DecodeString(cert)
	if e != nil {
		return "ERR"
	}
	crt, e := x509.ParseCertificate(raw)
	if e != nil {
		return "ERR"
	}
	roots := x509.NewCertPool()
	roots.AddCert(crt)
	if _, e = srv.Up(ctx); e != nil {
		return "ERR"
	}
	tr := &http.Transport{DialContext: srv.Dial, TLSClientConfig: &tls.Config{RootCAs: roots, MinVersion: tls.VersionTLS12}, DisableKeepAlives: true}
	var body io.Reader = bytes.NewBufferString(data)
	if route == "/image" {
		if len(data) != 36 || strings.ContainsAny(data, "/\\.") {
			return "ERR"
		}
		img, e := os.Open(dir + "/../app_receipts/" + data)
		if e != nil {
			return "ERR"
		}
		defer img.Close()
		body = img
	}
	req, e := http.NewRequestWithContext(ctx, "POST", "https://"+host+":28473"+route, body)
	if e != nil {
		return "ERR"
	}
	req.Header.Set("Authorization", "Bearer "+token)
	resp, e := tr.RoundTrip(req)
	if e != nil {
		return "ERR"
	}
	defer resp.Body.Close()
	if resp.StatusCode != 200 {
		return "ERR"
	}
	if route == "/apk" {
		f, e := os.Create(dir + "/update.apk")
		if e != nil {
			return "ERR"
		}
		n, e := io.Copy(f, io.LimitReader(resp.Body, 64<<20))
		f.Close()
		if e != nil || n >= 64<<20 || n != resp.ContentLength {
			return "ERR"
		}
		return "OK"
	}
	b, e := io.ReadAll(io.LimitReader(resp.Body, 262144))
	if e != nil {
		return "ERR"
	}
	return base64.StdEncoding.EncodeToString(b)
}

//export bridge
func bridge(dir, ip, host, token, cert, route, data *C.char) *C.char {
	return C.CString(request(C.GoString(dir), C.GoString(ip), C.GoString(host), C.GoString(token), C.GoString(cert), C.GoString(route), C.GoString(data)))
}
func main() {}
