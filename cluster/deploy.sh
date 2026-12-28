#!/usr/bin/env bash
# Runs in the container "deployer". Safe to repeat: every step only changes what is different.
set -euo pipefail

NGINX_INGRESS_CHART=2.9.2
HEADLAMP_CHART=0.47.0
PROMETHEUS_CHART=31.3.3
GRAFANA_CHART=15.7.0

# The file is written for your machine (127.0.0.1); in here the API server has another name
export KUBECONFIG=/tmp/kubeconfig HELM_CACHE_HOME=/tmp/helm HELM_CONFIG_HOME=/tmp/helm HELM_DATA_HOME=/tmp/helm
(umask 077; sed 's#https://127.0.0.1:6443#https://k3s-server:6443#' cluster/kubeconfig/kubeconfig.yaml > "$KUBECONFIG")

step() { printf '\n── %s\n' "$*"; }

step "Waiting for the nodes"
until [ "$(kubectl get nodes --no-headers 2>/dev/null | wc -l)" -ge 3 ]; do sleep 2; done
kubectl wait --for=condition=Ready node --all --timeout=180s

step "Namespaces, rights, policies and log collector"
kubectl apply -f cluster/platform/

step "NGINX ingress controller"
helm upgrade --install nginx-ingress oci://ghcr.io/nginx/charts/nginx-ingress --version "$NGINX_INGRESS_CHART" \
  --namespace nginx-ingress -f cluster/values-nginx-ingress.yaml --wait --timeout 5m >/dev/null

step "Headlamp dashboard"
helm upgrade --install headlamp headlamp --repo https://kubernetes-sigs.github.io/headlamp/ --version "$HEADLAMP_CHART" \
  --namespace headlamp -f cluster/values-headlamp.yaml --wait --timeout 5m >/dev/null

step "Prometheus and Grafana"
# --server-side: the files are too big for the annotation that a normal "apply" writes
kubectl create configmap grafana-dashboards -n monitoring --from-file=cluster/dashboards --dry-run=client -o yaml \
  | kubectl apply --server-side --force-conflicts -f -
helm upgrade --install prometheus prometheus --repo https://prometheus-community.github.io/helm-charts --version "$PROMETHEUS_CHART" \
  --namespace monitoring -f cluster/values-prometheus.yaml --wait --timeout 5m >/dev/null &
prometheus=$!
helm upgrade --install grafana grafana --repo https://grafana-community.github.io/helm-charts --version "$GRAFANA_CHART" \
  --namespace monitoring -f cluster/values-grafana.yaml --wait --timeout 5m >/dev/null
wait "$prometheus"

# The tag 1.0.0 stays the same after a code change, the digest doesn't. With the digest Kubernetes notices a new
# image and starts a rollout, and every pod is certain to run the same one.
digest() {
  curl -fsSI -H 'Accept: application/vnd.oci.image.index.v1+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.docker.distribution.manifest.v2+json' \
    "http://registry:5000/v2/shop/$1/manifests/1.0.0" | tr -d '\r' | awk 'tolower($1) == "docker-content-digest:" { print $2 }'
}
catalog_digest=$(digest catalog-service)
order_digest=$(digest order-service)

step "Shop: PostgreSQL, catalog-service, order-service ($SHOP_ENVIRONMENT)"
helm upgrade --install shop helm/shop --namespace shop -f "helm/shop/values-$SHOP_ENVIRONMENT.yaml" \
  --set "catalog.image.digest=$catalog_digest" --set "order.image.digest=$order_digest" \
  --rollback-on-failure --timeout 6m >/dev/null

kubectl get pods -n shop -o wide
cat <<TEXT

────────────────────────────────────────────────────────────────────────────
Products    http://shop.localhost:8088/api/products?expand=orders
Orders      http://shop.localhost:8088/api/orders?expand=products
Swagger UI  http://shop.localhost:8088/api/products/swagger-ui.html
            http://shop.localhost:8088/api/orders/swagger-ui.html
Grafana     http://grafana.localhost:8088     admin / admin
Dashboard   http://dashboard.localhost:8088   token (valid for 24 hours):

$(kubectl create token dashboard-user -n headlamp --duration=24h)

kubectl     export KUBECONFIG=\$PWD/cluster/kubeconfig/kubeconfig.yaml
────────────────────────────────────────────────────────────────────────────
TEXT
