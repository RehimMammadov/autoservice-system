{{- define "autoservice.chart" -}}
{{ .Chart.Name }}-{{ .Chart.Version | replace "+" "_" }}
{{- end -}}

{{- define "autoservice.labels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/part-of: autoservice
app.kubernetes.io/version: {{ .root.Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .root.Release.Service }}
helm.sh/chart: {{ include "autoservice.chart" .root }}
{{- end -}}

{{- define "autoservice.podLabels" -}}
app: {{ .name }}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/part-of: autoservice
{{- end -}}

{{- define "autoservice.image" -}}
{{- $image := .root.Values.image -}}
{{- if $image.registry -}}
{{ $image.registry }}/{{ $image.namePrefix }}{{ .name }}:{{ $image.tag }}
{{- else -}}
{{ $image.namePrefix }}{{ .name }}:{{ $image.tag }}
{{- end -}}
{{- end -}}

{{- define "autoservice.secretEnv" -}}
- name: {{ .env }}
  valueFrom:
    secretKeyRef:
      name: {{ .root.Values.existingSecret }}
      key: {{ .key }}
{{- end -}}

{{- define "autoservice.configChecksum" -}}
{{ include (print .Template.BasePath "/configmap.yaml") . | sha256sum }}
{{- end -}}
