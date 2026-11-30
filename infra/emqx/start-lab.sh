#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
mkdir -p local

if [[ ! -f local/server.pem || ! -f local/server.key ]]; then
  openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj '/CN=localhost' \
    -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' \
    -keyout local/server.key -out local/server.pem
fi

if [[ ! -f local/users.csv ]]; then
  {
    echo 'user_id,password,is_superuser'
    for role in app control camera observer; do
      echo "marea-$role,$(openssl rand -hex 24),false"
    done
  } > local/users.csv
fi

# El usuario local mantiene privados el certificado y el CSV. El broker aplica las cuentas al arrancar.
lab_uid=$(id -u)
lab_gid=$(id -g)
lab_storage="uid=$lab_uid,gid=$lab_gid,mode=0700"
docker run --rm --detach --name marea-emqx-lab \
  --user "$lab_uid:$lab_gid" \
  --tmpfs "/opt/emqx/data:$lab_storage" \
  --tmpfs "/opt/emqx/log:$lab_storage" \
  -e "EMQX_NODE__COOKIE=$(openssl rand -hex 24)" \
  -p 127.0.0.1:8883:8883 \
  -v "$PWD/lab.hocon:/opt/emqx/etc/base.hocon:ro" \
  -v "$PWD/acl.conf:/opt/emqx/etc/lab-acl.conf:ro" \
  -v "$PWD/local:/opt/emqx/lab:ro" \
  emqx/emqx:5.8.8
