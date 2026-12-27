{{- define "microservice.selector" -}}
app.kubernetes.io/name: {{ required "name is required" .Values.name }}
{{- end }}

{{- define "microservice.labels" -}}
{{ include "microservice.selector" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/part-of: shop
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}
