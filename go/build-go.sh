#!/bin/bash
set -e

# Configurações de ambiente
export ANDROID_HOME=/home/joseti/Android/Sdk
export ANDROID_NDK_HOME=$(ls -d /home/joseti/Android/Sdk/ndk/* | head -n 1)
export PATH=$PATH:$(go env GOPATH)/bin

# Verifica se gomobile está instalado
if ! command -v gomobile &> /dev/null; then
    echo "gomobile não encontrado. Instalando..."
    go install golang.org/x/mobile/cmd/gomobile@latest
    go install golang.org/x/mobile/cmd/gobind@latest
    gomobile init
fi

# Cria diretório de destino
mkdir -p ../app/libs

# Compila para Android (várias arquiteturas para compatibilidade)
# US: Adicionamos tags para omitir componentes que usam netlink/rotas/kernel e não funcionam no Android
# ts_omit_netlink: fundamental para evitar "permission denied" no Android 11+
# ts_omit_tap: omite suporte a TAP (não usado no Android)
# ts_omit_osrouter: omite configuração de roteamento do SO (usa netlink no Linux)
# ts_omit_tundevstats: omite estatísticas de TUN via netlink
# ts_omit_iptables: omite configuração de iptables/nftables
# ts_omit_linkspeed: omite detecção de velocidade de link (usa netlink)
# ts_omit_routecheck: omite verificação de rotas
echo "Compilando tsnetlib.aar..."
gomobile bind -target=android/arm,android/arm64,android/386,android/amd64 -androidapi 21 -tags=ts_omit_netlink,ts_omit_tap,ts_omit_osrouter,ts_omit_tundevstats,ts_omit_iptables,ts_omit_linkspeed,ts_omit_routecheck -v -o ../app/libs/tsnetlib.aar ./tsnetlib

echo "Compilação concluída: app/libs/tsnetlib.aar"
