# Keep rules applied to apps that depend on :adkit.
# The Google Mobile Ads, UMP and Firebase SDKs ship their own consumer rules.

# Views created from XML by class name
-keep class com.adkit.ui.AdSlotView { <init>(...); }
-keep class com.adkit.ui.BannerSlotView { <init>(...); }
-keep class com.adkit.ui.NativeSlotView { <init>(...); }
