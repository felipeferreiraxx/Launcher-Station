#!/system/bin/sh
# Local copy only. Run on an already authorized Android owner session, never unlock a bootloader.
# Only the original US/EU Station 3.0.9 disc in the selected Station profile can be copied.
set -eu
PATH=/system/bin:/system/xbin
export PATH
stop() { printf '%s\n' "$1" >&2; exit 1; }
[ "$(id -u)" = 0 ] || stop 'Sem acesso administrativo pré-existente. Nenhum arquivo foi alterado.'
[ "$(am get-current-user)" = 0 ] || stop 'Use o usuário principal deste aparelho.'
old=app.launcherstation.mobile.pilot3.r9.bt3
new=app.launcherstation.mobile.station.bt3
pm path "$old" | grep -q '^package:' || stop 'A 3.0.9 não está instalada.'
pm path "$new" | grep -q '^package:' || stop 'Instale a 3.0.11 sem remover a antiga.'
profile=${1:-0}
case "$profile" in ''|*[!0-9]*) stop 'Perfil inválido.';; esac
[ "${#profile}" -le 6 ] || stop 'Perfil inválido.'
base="/data/user/0/$old"
dir="$base/no_backup/psp-$profile"
[ -d "$dir" ] && [ ! -L "$dir" ] && [ ! -L "$base/no_backup" ] && [ ! -L "$base" ] || stop 'Biblioteca privada do perfil não localizada.'
source=''
for file in "$dir"/*.ps2.iso; do
    [ -f "$file" ] && [ ! -L "$file" ] || continue
    name=${file##*/}
    [ "${#name}" = 44 ] || continue
    printf '%s\n' "$name" | grep -Eq '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\.ps2\.iso$' || continue
    bytes=$(stat -c %s "$file")
    case "$bytes" in
        3020816384) edition=USA; expected=a1c4d21c154da8b1d4b15055907edb0abb055e63 ;;
        3199631360) edition=PAL; expected=3d930092355680258fc58d2e6b23e8797bfaf948 ;;
        *) continue ;;
    esac
    echo 'Conferindo a edição da ISO local…'
    actual=$(sha1sum "$file")
    [ "${actual%% *}" = "$expected" ] || continue
    source=$file
    break
done
[ -n "$source" ] || stop 'Não encontrei uma edição compatível neste perfil.'
downloads=/storage/emulated/0/Download
[ -d "$downloads" ] && [ ! -L "$downloads" ] || stop 'Pasta Downloads não disponível.'
target="$downloads/Station-309-$edition"
result="$target/Tenkaichi-3-$edition.iso"
if [ -e "$target" ] || [ -L "$target" ]; then
    if [ ! -L "$target" ] && [ ! -L "$result" ] && [ -f "$result" ]; then
        actual=$(sha1sum "$result")
        if [ "${actual%% *}" = "$expected" ]; then echo "Cópia já verificada em $result"; exit 0; fi
    fi
    stop 'Destino já ocupado. Nada foi substituído.'
fi
set -f
set -- $(df -k "$downloads" | tail -n 1)
kb=${4:-}
case "$kb" in ''|*[!0-9]*) stop 'Não consegui medir o espaço livre.';; esac
[ "$((kb * 1024))" -ge "$((2 * bytes + 536870912))" ] || stop 'Libere espaço para a cópia e a importação, mantendo a 3.0.9 e os dados dela.'
mkdir "$target" || stop 'Não consegui reservar o destino.'
temp="$target/.copia-incompleta"
set -C
echo 'Copiando no aparelho. A instalação antiga permanece intacta.'
cat "$source" > "$temp"
[ "$(stat -c %s "$temp")" = "$bytes" ] || stop 'Cópia incompleta.'
actual=$(sha1sum "$temp")
[ "${actual%% *}" = "$expected" ] || stop 'Falha de integridade.'
mv -n "$temp" "$result"
[ ! -e "$temp" ] && [ -f "$result" ] || stop 'Não foi possível concluir a cópia.'
echo "Cópia verificada em $result"
echo 'Na 3.0.11, escolha Adicionar jogo e Tenkaichi 3 • importar ISO de PS2. Selecione a cópia em Downloads.'
