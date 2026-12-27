#!/usr/bin/env bash
# A worker node loses power. Watch how long Kubernetes waits before it replaces the pods.
# Takes about 7 minutes. Run it from the root of the repository.
set -euo pipefail
export KUBECONFIG=${KUBECONFIG:-$PWD/cluster/kubeconfig/kubeconfig.yaml}

node=$(kubectl get pods -n shop -l app.kubernetes.io/name=order-service -o jsonpath='{.items[0].spec.nodeName}')
trap 'docker compose start "$node"' EXIT
start=$(date +%s)
say() { printf '%4ss  %s\n' "$(( $(date +%s) - start ))" "$*"; }

docker compose kill "$node"
say "$node is off. order-service ran there"
until kubectl get node "$node" --no-headers | grep -q NotReady; do sleep 2; done
say "the control plane noticed: the node is NotReady, its pods get no more traffic"
until kubectl get pods -n shop -l app.kubernetes.io/name=order-service --no-headers \
      -o custom-columns=N:.spec.nodeName,R:.status.containerStatuses[0].ready | grep -v "^$node " | grep -q true; do sleep 5; done
say "a new pod runs on the other node"
kubectl get pods -n shop -o wide
echo "If postgres-0 was on that node, it stays Terminating: its name and its disk belong to exactly one pod."
