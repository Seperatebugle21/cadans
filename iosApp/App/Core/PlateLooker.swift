import CadansCore
import CoreML
import SwiftUI

/// Looks at a photo of a plate, completely on the device. The first model sees what is where, the second one knows food:
/// docs/AI_MODELS.md tells where they come from and how well they do. They need a lot of memory, so they are gone again after each photo.
enum PlateLooker {
    enum Trouble: Error { case unusable }

    private static let input = 256

    static func look(_ square: CGImage, shot: PlateShot, foods: [PlateFood]) throws -> [PlateItem] {
        PlateReader.shared.read(numbers: try numbers(square), foods: foods, shot: shot)
    }

    static func numbers(_ square: CGImage) throws -> PlateNumbers {
        let seen = try run("PlateEyes", ["image": MLFeatureValue(shapedArray: try pixels(square))])
        let found = try run("PlateFood", ["tokens": try value(seen, "tokens"), "pool": try value(seen, "pool")])
        return SwiftNamesKt.plateNumbers(
            present: try data(found, "present"), here: try data(found, "here"), weight: try data(found, "weight"), middle: try data(found, "middle"),
            food: try data(found, "food"), mass: try data(found, "mass"), rich: try data(found, "rich")
        )
    }

    static func run(_ name: String, _ inputs: [String: MLFeatureValue]) throws -> MLFeatureProvider {
        guard let place = Bundle.main.url(forResource: name, withExtension: "mlmodelc") else { throw Trouble.unusable }
        let settings = MLModelConfiguration()
        #if targetEnvironment(simulator)
        // The graphics of a simulator give other numbers than a phone.
        settings.computeUnits = .cpuOnly
        #else
        // The Neural Engine counts with 16 bits, which is too few for these models.
        settings.computeUnits = .cpuAndGPU
        #endif
        return try MLModel(contentsOf: place, configuration: settings).prediction(from: MLDictionaryFeatureProvider(dictionary: inputs))
    }

    static func value(_ from: MLFeatureProvider, _ name: String) throws -> MLFeatureValue {
        guard let value = from.featureValue(for: name) else { throw Trouble.unusable }
        return value
    }

    /// All numbers after each other. The memory of Core ML itself can have gaps.
    private static func data(_ from: MLFeatureProvider, _ name: String) throws -> Data {
        guard let numbers = try value(from, name).shapedArrayValue(of: Float.self)?.scalars else { throw Trouble.unusable }
        return numbers.withUnsafeBufferPointer { Data(buffer: $0) }
    }

    /// Red, green and blue from -1 to 1.
    static func pixels(_ square: CGImage) throws -> MLShapedArray<Float> {
        let side = input
        var bytes = [UInt8](repeating: 0, count: side * side * 4)
        let drawn = bytes.withUnsafeMutableBytes { memory -> Bool in
            guard let space = CGColorSpace(name: CGColorSpace.sRGB),
                  let canvas = CGContext(data: memory.baseAddress, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side * 4, space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)
            else { return false }
            canvas.interpolationQuality = .high
            canvas.draw(square, in: CGRect(x: 0, y: 0, width: side, height: side))
            return true
        }
        guard drawn else { throw Trouble.unusable }
        var numbers = [Float]()
        numbers.reserveCapacity(side * side * 3)
        for start in stride(from: 0, to: bytes.count, by: 4) {
            for color in 0..<3 { numbers.append(Float(bytes[start + color]) / 127.5 - 1) }
        }
        return MLShapedArray(scalars: numbers, shape: [1, side, side, 3])
    }
}

extension UIImage {
    /// The square around a place of the photo, with sides of so many points of the photo. What falls outside the photo is grey.
    func cut(around middle: CGPoint, side: CGFloat) -> UIImage {
        let out: CGFloat = 1024
        let scale = out / side
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        return UIGraphicsImageRenderer(size: CGSize(width: out, height: out), format: format).image { canvas in
            UIColor.gray.setFill()
            canvas.fill(CGRect(x: 0, y: 0, width: out, height: out))
            draw(in: CGRect(x: out / 2 - middle.x * size.width * scale, y: out / 2 - middle.y * size.height * scale, width: size.width * scale, height: size.height * scale))
        }
    }

    /// The square in the middle, which is what the screen of the camera shows.
    var middle: UIImage { cut(around: CGPoint(x: 0.5, y: 0.5), side: min(size.width, size.height)) }
}
