#!/usr/bin/env bash

function pre_md {
  pushd ./wiki && for f in *; do mv "$f" "$f.md"; done && popd
}

function create_docs {
  sbt wiki/mdoc
}

function post_md {
  pushd ./wiki && for f in *; do mv "$f" "${f%%.*}"; done && popd
}

function cleanup {
  for changed in $(git diff --name-only ./*.md); do
    src=$(echo "$changed" | sed 's|.md||g')
    git diff --name-only ./wiki | grep "wiki/${src}" &> /dev/null

    if [[ "$?" -ne 0 ]]; then
      git checkout "$changed"
    fi
  done
}

function print_success {
  cat <<EOF

███████╗██╗   ██╗ ██████╗ ██████╗███████╗███████╗███████╗██╗██╗██╗
██╔════╝██║   ██║██╔════╝██╔════╝██╔════╝██╔════╝██╔════╝██║██║██║
███████╗██║   ██║██║     ██║     █████╗  ███████╗███████╗██║██║██║
╚════██║██║   ██║██║     ██║     ██╔══╝  ╚════██║╚════██║╚═╝╚═╝╚═╝
███████║╚██████╔╝╚██████╗╚██████╗███████╗███████║███████║██╗██╗██╗
╚══════╝ ╚═════╝  ╚═════╝ ╚═════╝╚══════╝╚══════╝╚══════╝╚═╝╚═╝╚═╝

EOF
}

function print_help {
  cat <<EOF
usage: build-wiki.sh [command]

These are the available commands:

    preprocess: Renames the files in the "wiki" folder to include the ".md" extension (otherwise the show twice in GitHub).
    postprocess: Removes the ".md" extension added during the "preprocess" command.
    generate: Runs mdoc

If the command is empty, the preprocess, generate, and postprocess are run in that order.
EOF
}

cmd="$1"

if [[ -z "$cmd" ]]; then
  pre_md && create_docs && post_md && cleanup && print_success
elif [[ "$cmd" == "preprocess" ]]; then
  pre_md
elif [[ "$cmd" == "postprocess" ]]; then
  post_md
elif [[ "$cmd" == "generate" ]]; then
  create_docs
elif [[ "$cmd" == "cleanup" ]]; then
  cleanup
else
  print_help
fi
