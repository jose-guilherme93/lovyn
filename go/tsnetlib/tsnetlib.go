package tsnetlib

import (
	"context"
	"fmt"
	"io"
	"log"
	"net"
	"os"
	"tailscale.com/tsnet"
	"time"
	"tailscale.com/net/netmon"
)

var srv *tsnet.Server

func Start(dir, hostname, authKey string) error {
	if srv != nil {
		return nil
	}

	// T077: Define HOME para o diretório de dados do app.
	// O Tailscale usa isso para encontrar um local seguro para arquivos de log/config.
	// Sem isso, ele crasha no Android com "no safe place found to store log state".
	os.Setenv("HOME", dir)
	os.Setenv("XDG_CONFIG_HOME", dir)

	// T077: O segredo para Android 11+ é evitar que o Go tente usar netlink.
	// Ao registrar um getter vazio, o monitor de rede padrão pula a descoberta via netlink
	// que causa "permission denied" no Android.
	netmon.RegisterInterfaceGetter(func() ([]netmon.Interface, error) {
		return nil, nil
	})

	srv = &tsnet.Server{
		Dir:            dir,
		Hostname:       hostname,
		AuthKey:        authKey,
		Logf:           func(format string, args ...any) { log.Printf("TSNET: "+format, args...) },
		Ephemeral:      true,
	}

	if err := srv.Start(); err != nil {
		log.Printf("TSNET Critical: Failed to start server: %v", err)
		return err
	}

	// T077: Inicia a conexão em background.
	go func() {
		log.Printf("TSNET: Chamando srv.Up()...")
		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Minute)
		defer cancel()

		if _, err := srv.Up(ctx); err != nil {
			log.Printf("TSNET: Erro no srv.Up(): %v", err)
		} else {
			log.Printf("TSNET: srv.Up() concluído com sucesso.")
		}
	}()

	return nil
}

func BringUp() error {
	if srv == nil {
		return fmt.Errorf("tsnet server not started")
	}
	// T077: Avoid srv.Up() as it triggers netlink routing table checks.
	// Instead, just wait for the server to have a status.
	lc, err := srv.LocalClient()
	if err != nil {
		return err
	}

	for i := 0; i < 30; i++ {
		status, err := lc.Status(context.Background())
		if err == nil && len(status.TailscaleIPs) > 0 {
			return nil
		}
		time.Sleep(2 * time.Second)
	}
	return fmt.Errorf("timeout waiting for tailscale status")
}

func GetIP() string {
	if srv == nil {
		return ""
	}
	lc, err := srv.LocalClient()
	if err != nil {
		return ""
	}
	status, err := lc.Status(context.Background())
	if err != nil {
		log.Printf("tsnet status error: %v", err)
		return ""
	}
	if len(status.TailscaleIPs) > 0 {
		return status.TailscaleIPs[0].String()
	}
	return ""
}

func GetDNSName() string {
	if srv == nil {
		return ""
	}
	lc, err := srv.LocalClient()
	if err != nil {
		return ""
	}
	status, err := lc.Status(context.Background())
	if err != nil {
		log.Printf("tsnet status error: %v", err)
		return ""
	}
	if status.Self != nil {
		return status.Self.DNSName
	}
	return ""
}

func Stop() error {
	if srv != nil {
		err := srv.Close()
		srv = nil
		return err
	}
	return nil
}

func Proxy(listenPort int, targetAddr string) error {
	if srv == nil {
		return fmt.Errorf("tsnet server not started")
	}

	ln, err := srv.Listen("tcp", fmt.Sprintf(":%d", listenPort))
	if err != nil {
		return err
	}

	go func() {
		for {
			conn, err := ln.Accept()
			if err != nil {
				log.Printf("tsnet accept error: %v", err)
				return
			}
			go handleProxy(conn, targetAddr)
		}
	}()

	return nil
}

func handleProxy(clientConn net.Conn, targetAddr string) {
	defer clientConn.Close()
	targetConn, err := net.Dial("tcp", targetAddr)
	if err != nil {
		log.Printf("proxy dial error: %v", err)
		return
	}
	defer targetConn.Close()

	go io.Copy(targetConn, clientConn)
	io.Copy(clientConn, targetConn)
}
