import AVFoundation
import AppKit
setvbuf(stdout,nil,_IONBF,0)
let a=CommandLine.arguments; let dir=a[1], fps=Int32(a[2])!, audio=URL(fileURLWithPath:a[3]), out=URL(fileURLWithPath:a[4])
let files=try! FileManager.default.contentsOfDirectory(atPath:dir).filter{$0.hasSuffix(".jpg")}.sorted()
let W=1080,H=1920
let tmp=URL(fileURLWithPath:dir+"/../v.mov"); try? FileManager.default.removeItem(at:tmp); try? FileManager.default.removeItem(at:out)
let w=try! AVAssetWriter(outputURL:tmp,fileType:.mov)
let inp=AVAssetWriterInput(mediaType:.video,outputSettings:[AVVideoCodecKey:AVVideoCodecType.h264,AVVideoWidthKey:W,AVVideoHeightKey:H,AVVideoCompressionPropertiesKey:[AVVideoAverageBitRateKey:10_000_000]])
inp.expectsMediaDataInRealTime=false
let ad=AVAssetWriterInputPixelBufferAdaptor(assetWriterInput:inp,sourcePixelBufferAttributes:[kCVPixelBufferPixelFormatTypeKey as String:kCVPixelFormatType_32ARGB,kCVPixelBufferWidthKey as String:W,kCVPixelBufferHeightKey as String:H])
w.add(inp); guard w.startWriting() else { print("start fail",w.error as Any); exit(1) }; w.startSession(atSourceTime:.zero)
for (i,f) in files.enumerated(){
  autoreleasepool{
  let src=CGImageSourceCreateWithURL(URL(fileURLWithPath:dir+"/"+f) as CFURL,nil)!; let img=CGImageSourceCreateImageAtIndex(src,0,nil)!
  var pb:CVPixelBuffer?; CVPixelBufferPoolCreatePixelBuffer(nil,ad.pixelBufferPool!,&pb)
  CVPixelBufferLockBaseAddress(pb!,[])
  let c=CGContext(data:CVPixelBufferGetBaseAddress(pb!),width:W,height:H,bitsPerComponent:8,bytesPerRow:CVPixelBufferGetBytesPerRow(pb!),space:CGColorSpaceCreateDeviceRGB(),bitmapInfo:CGImageAlphaInfo.noneSkipFirst.rawValue)!
  c.draw(img,in:CGRect(x:0,y:0,width:W,height:H)); CVPixelBufferUnlockBaseAddress(pb!,[])
  var n=0; while !inp.isReadyForMoreMediaData && n<5000 { usleep(2000); n+=1 }
  if !ad.append(pb!,withPresentationTime:CMTime(value:CMTimeValue(i),timescale:fps)) { print("append fail",i,w.error as Any); exit(1) }
  }
  if i%200==0 { print("frame",i) }
}
inp.markAsFinished(); let s=DispatchSemaphore(value:0); w.finishWriting{ s.signal() }; s.wait(); print("video written",w.status.rawValue)
let comp=AVMutableComposition(); let v=AVURLAsset(url:tmp), au=AVURLAsset(url:audio)
let vt=comp.addMutableTrack(withMediaType:.video,preferredTrackID:kCMPersistentTrackID_Invalid)!
try! vt.insertTimeRange(CMTimeRange(start:.zero,duration:v.duration),of:v.tracks(withMediaType:.video)[0],at:.zero)
let at=comp.addMutableTrack(withMediaType:.audio,preferredTrackID:kCMPersistentTrackID_Invalid)!
try! at.insertTimeRange(CMTimeRange(start:.zero,duration:min(au.duration,v.duration)),of:au.tracks(withMediaType:.audio)[0],at:.zero)
let ex=AVAssetExportSession(asset:comp,presetName:AVAssetExportPresetHighestQuality)!
ex.outputURL=out; ex.outputFileType = .mp4; ex.exportAsynchronously{ s.signal() }
if s.wait(timeout:.now()+120) == .timedOut { print("export timed out"); exit(1) }
print(ex.status == .completed ? "ok" : "fail \(String(describing:ex.error))")
