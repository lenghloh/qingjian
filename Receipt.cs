using System;
using Windows.Media.Ocr;
using Windows.Graphics.Imaging;
using Windows.Storage;
using Windows.Globalization;
class Receipt {
 static T Wait<T>(Windows.Foundation.IAsyncOperation<T> op){while(op.Status==Windows.Foundation.AsyncStatus.Started) System.Threading.Thread.Sleep(10);return op.GetResults();}
 static void Main(string[] args){
  Console.OutputEncoding=new System.Text.UTF8Encoding(false);
  var file=Wait(StorageFile.GetFileFromPathAsync(args[0]));
  using(var stream=Wait(file.OpenAsync(FileAccessMode.Read))){
   var decoder=Wait(BitmapDecoder.CreateAsync(stream));
   if(decoder.PixelWidth>4096||decoder.PixelHeight>4096||decoder.PixelWidth*decoder.PixelHeight>11000000)throw new Exception();
   using(var bitmap=Wait(decoder.GetSoftwareBitmapAsync(BitmapPixelFormat.Bgra8,BitmapAlphaMode.Premultiplied))){
    var engine=OcrEngine.TryCreateFromLanguage(new Language("zh-Hans-CN"));
    var result=Wait(engine.RecognizeAsync(bitmap));
    foreach(var line in result.Lines)Console.WriteLine(line.Text);
   }
  }
 }
}
