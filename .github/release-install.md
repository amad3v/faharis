### Install

Android 12 or later: `faharis-${VERSION}.apk`. Its signing certificate's SHA-256 is
`01:0E:E6:98:8E:6E:92:29:84:01:67:D4:19:8F:4B:B2:E9:BC:5F:93:29:AA:11:FC:61:C0:6B:CB:32:E7:32:9B`
(`apksigner verify --print-certs`, or an app such as AppVerifier, shows it). Updates install over it only when
signed with that same certificate.

Check the download first:

```sh
curl -sL https://github.com/amad3v.gpg | gpg --import   # the signing key, once
gpg --verify SHA256SUMS.asc SHA256SUMS
sha256sum --check --ignore-missing SHA256SUMS
```

Signing key: Mohamed Jouini <amad3v@gmail.com>, fingerprint
`6A70 0E00 3968 20D9 3A82  9FF9 1CAC 141C 3451 6CB6`.
