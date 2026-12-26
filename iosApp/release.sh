#!/bin/zsh
# Builds the App Store version and uploads it to App Store Connect. Raise APP_BUILD_NUMBER in ../version.xcconfig first.
# Needs Xcode signed in to team 64Y9XZC8HG. Usage: ./release.sh [export]   ("export" only writes the .ipa to build/store/out)
#
# The archive is built unsigned and signed ad hoc, because Xcode's own archive signing asks for a development profile,
# and Apple makes none for a team without a registered iPhone. The export step then signs with the cloud certificate.
set -e
cd "${0:A:h}"
out=build/store; mode=${1:-upload}
rm -rf $out && mkdir -p $out
xcodegen generate
xcodebuild archive -project Nonocraft.xcodeproj -scheme Nonocraft -configuration Release -destination 'generic/platform=iOS' \
  -derivedDataPath build/dd -archivePath $out/Nonocraft.xcarchive -skipMacroValidation CODE_SIGNING_ALLOWED=NO > $out/archive.log
app=$out/Nonocraft.xcarchive/Products/Applications/Nonocraft.app
for f in $app/Frameworks/*.framework; do codesign -f -s - $f; done
codesign -f -s - --entitlements iosApp/Nonocraft.entitlements --generate-entitlement-der $app
plutil -replace ApplicationProperties.Team -string 64Y9XZC8HG $out/Nonocraft.xcarchive/Info.plist
cat > $out/export.plist <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>method</key><string>app-store-connect</string>
<key>destination</key><string>$mode</string>
<key>teamID</key><string>64Y9XZC8HG</string>
<key>signingStyle</key><string>automatic</string>
<key>manageAppVersionAndBuildNumber</key><false/>
</dict></plist>
PLIST
xcodebuild -exportArchive -archivePath $out/Nonocraft.xcarchive -exportOptionsPlist $out/export.plist -exportPath $out/out -allowProvisioningUpdates
