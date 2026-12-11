import mongoose, { Schema, Document, Model } from 'mongoose';

export interface IWatchItem {
  symbol: string; // 116.00700
  code: string; // 00700
  name: string; // 腾讯控股
}

export interface IStockWatch extends Document {
  userId: string;
  items: IWatchItem[];
  createdAt: Date;
  updatedAt: Date;
}

const WatchItemSchema = new Schema(
  {
    symbol: { type: String, required: true },
    code: { type: String, required: true },
    name: { type: String, default: '' },
  },
  { _id: false }
);

const StockWatchSchema = new Schema<IStockWatch>(
  {
    userId: { type: String, required: true, unique: true, index: true },
    items: { type: [WatchItemSchema], default: [] },
  },
  { timestamps: true }
);

const StockWatch: Model<IStockWatch> =
  mongoose.models.StockWatch || mongoose.model<IStockWatch>('StockWatch', StockWatchSchema);

export default StockWatch;
