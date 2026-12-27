#!/usr/bin/env bash
# For labs/10-gateway-canary.yaml:   docker compose run --rm deployer bash cluster/install-gateway.sh
# k3s brings the Gateway API itself (the object types). This installs NGINX Gateway Fabric, which carries it out.
set -euo pipefail

export KUBECONFIG=/tmp/kubeconfig HELM_CACHE_HOME=/tmp/helm HELM_CONFIG_HOME=/tmp/helm HELM_DATA_HOME=/tmp/helm
(umask 077; sed 's#https://127.0.0.1:6443#https://k3s-server:6443#' cluster/kubeconfig/kubeconfig.yaml > "$KUBECONFIG")

helm upgrade --install gateway oci://ghcr.io/nginx/charts/nginx-gateway-fabric --version 2.9.2 \
  --namespace nginx-gateway --create-namespace --set nginx.service.externalTrafficPolicy=Cluster \
  --set nginxGateway.productTelemetry.enable=false --wait --timeout 5m
